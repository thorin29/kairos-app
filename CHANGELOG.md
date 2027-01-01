# Changelog

## 0.688.0

- Tapping a check task (its row or its circle, on Tasks and Home) opens `CheckTaskSheet` instead of ticking it: Last replaced, Next check, Replace by, then Still good or Replaced it. Before it's due (server 0.931+, `TaskCheckDto.early`) it reads Checked, still good, which changes nothing. The Replaced button beside the row is gone.

## 0.687.0

- Weekly training's This week draws a red outline just outside a day whose workout was done on a later day (server 0.930+, `TrainingDayDto.late`). Every day keeps room for the outline, so the tiles line up.

## 0.686.1

- Ice time: an open section's Sign up ↗ sits on the line under its name, lined up with it, so opening a section no longer squeezes a name like "Youth open hockey" onto two lines.

## 0.686.0

- Fix: coming back to the app from the icon always opened Home. The log showed the screen being rebuilt each time, without the app restarting: the 2-second splash ran again, and the app started from scratch behind it. Three changes:
  - The splash shows once per run of the app (`SplashShown`), so a rebuilt screen restores where you were.
  - MainActivity is `singleTask`, so the icon brings back the running app instead of starting a second copy.
  - Each new screen of the app logs `activity create restored=… task=…` to diagnostics, to tell the two cases apart if it happens again.

## 0.685.0

- Holds show a "Best 0:52" chip (server 0.929+, `MovementLogDto.bestSeconds`), green and updated once beaten today, plus "New best" on the hold that beats history and today's earlier holds (`holdTop`, `isHoldBest`).

## 0.684.0

- Fix: the app crashed a few seconds after Done on a timer (ForegroundServiceDidNotStartInTimeException). Every timer tick asked Android to start the timer notification's service. When Done cleared the timer before the service had started, it stopped without going foreground, and Android crashes an app for that. Now the service is started once (`TimerLive.serviceOn`), always goes foreground before anything else, and stops itself when the timer clears. `TimerLive.clear` no longer stops it directly.

## 0.683.0

- Missed Max test singles (server 0.928+). An ✕ circle sits beside each attempt's check, in place of the plates icon (`SetRow.attempt`, `missed`, `MovementSetsViewModel.miss`). Missing drops the unticked sets after it and counts as done. Ticking a missed set makes it made. A missed set is never a new best. `MovementSetDto.missed`, `TargetSetDto.attempt`.
- In the Max test week, the program card and Your plan show "Training max · Est. max" (`TrainingMaxDto.est`).

## 0.682.0

- Your plan on cards. The program card's Change movements is a button. Start date, end date and pause sit on a Dates card with rows to tap (`PlanDateRow`). Parts and Extra lifts are white cards whose rows open with a tap (chevron) instead of Change / Edit links. "+ Add a part" is the app's outlined button, not purple. Rebuild with Build my plan has a Start over card, and an "Each day" label heads the day cards.

## 0.681.0

- A carry's new best reads "New best for 40 yd" (its distance unit), not reps. Deadlift days' posterior-chain Lift more list (server 0.927+) shows on its own, since the app reads groups from the server.

## 0.680.0

- "New best for N reps" only on the set that sets the record and any later set that beats it (`MovementSetsViewModel.isNewBest` counts today's earlier ticked sets), not on every set of a 5 × 10.

## 0.679.0

- One rule for a workout day (server 0.924+). Late days come from the server's dates (`lateDays`), so a day with only warm-up or cardio left still has its card. Progress counts lifts, warm-up and cardio. A late workout's page shows its cardio (`LateCardioCard`): "Covered by Run · Wed Dec 30" once any cardio that day covers it, otherwise a note to log it on today's page, plus Skip. Today's cardio card says when cardio from another day covered it.
- Late workouts done on a day stay on that day's list (any day, not just today) as "logged late" with a Logged badge. A past day's header says "logged late <day>" (`loggedLateOn`). Lift more also shows on a late day whose lifts are done while its cardio is still open. Rest all and the Workouts late count read `lateDays`.

## 0.678.0

- Lift more on a late workout (server 0.923+). Late workouts finished today come back as `lateDone` and stay on today's list as "logged late", so the late page doesn't close after the last lift. It shows that day's Lift more card (`lateLiftMore`), which adds to that day (`addLateLiftMore`, `dismissLateLiftMore`). Today's own Lift more is unchanged. Rest all and the Workouts late count ignore finished ones (`WorkoutBlock.lateDone`), and Lift more's lifts don't count toward the card's progress.

## 0.677.0

- Not playing before a game (server 0.922+): the Workouts card and the sport page show Not playing until the game ends, and Playing to undo (`WorkoutLogViewModel.setSportPlaying` → `/api/v1/sport/playing`). After it: "Did you play?" / "Yes, I played" / "You didn't play". Calendar game rows say Playing / Not playing (was "I'm playing") and now show on every sport event. Home asks "Did you play?" with a "Didn't play" pill.

## 0.676.1

- A late workout's card on today counts its day's warm-up (done or skipped) in its progress, as a normal day does (`lateWarmups` in `lateBlocks`). It still stays late until its lifts are done (server).

## 0.676.0

- A late workout opened from today shows its own day's warm-up first (server 0.921+: `OverdueWorkoutDto.warmups`). Ticking it counts for that day, done today; Skip and the routine switch work as on its day (`WorkoutLogViewModel.setLateWarmup`, `setLateWarmupSkipped`, `lateWarmups`).

## 0.675.0

- Sport calendars' games (server 0.920+): a game's page lists each person on the calendar as Playing / Not playing with a button to flip it for that game (`CalEventDto.play`, `PlayDto`, `SessionRepository.sportPlaying`, `CalendarViewModel.setPlaying`). Games not played (`didNotAttend`) are drawn faded in the time grid.

## 0.674.1

- `CheckSpecDto.replace` has no default, so it's always sent: JSON leaves defaults out, and a 12-month check arrived without it and saved as a plain task due today (server 0.919.1 also reads a missing one as 12).

## 0.674.0

- Check & replace reminders (server 0.919+): with Check & replace on, Assign task shows the due time and "Reminders for each check", sent in `check` (`CheckSpecDto.dueMinute`/`reminders`) and opened from edit-data.

## 0.673.0

- Check & replace tasks (server 0.918+). Assign task has a "Check & replace" switch: checks at set months, replace by, last replaced, and the first check's date; it saves as `check` on add and edit and opens with it. The Tasks list and the home card show a Replaced button on an open check (not at the last, where ticking it is the replacement). `TaskDto.check`, `TaskOpenDto.check`, `CheckSpecDto`, `SessionRepository.replacedTask`.

## 0.672.0

- BBB's 5 × 10 with another lift (server 0.915+): a "5 × 10" picker under each main lift in setup's Lifts step ("Same lift" or one of `suppOptions`, marked as a variation), its training max on the Maxes step (85% of the main lift's to start), and on the Weights step from the preview. Change movements sends it for the running program. The program card and Edit plan list it. DTOs: `ProgramRoleDto.suppOptions`, `ProgramInfoDto.supplemental` (`SupplementalMaxDto`).

## 0.671.0

- Edit plan: with no end date, Ends on shows where the program's cycle ends ("Boring But Big 7th week ends Feb 8"), from `spanEndsOn`/`endsOn`. Shown, not set: the plan carries on after it.

## 0.670.0

- 5/3/1 programs say when their 7th week ends ("Week 5 of 7 · 7th week ends Feb 8") on Programs and Edit plan, from the server's `spanEndsOn` (0.912+). `ProgramInfoDto.spanEndsOn`.

## 0.669.0

- A new program's setup starts its cardio and conditioning days from the program, not your old plan.
- Your plan and Programs show when the cycle ends.
- Build my plan: Change opens the program list, labelled like the web ("· 4 days").

## 0.668.1

- Fixes the 0.668.0 build.

## 0.668.0

- The week starts on Sunday in Workouts too: program setup, the week review, Build my plan and the lift charts' light weeks.

## 0.667.2

- Program setup's warm-up lists your other days with work too, so they can match the day.

## 0.667.1

- Fixes the 0.667.0 build.

## 0.667.0

- Program setup: keep your regular warm-up and pick the days that match their workout instead.
- Program setup: a Lift more step for each muscle group's extra lifts.
- Editing extra lifts opens its own page.

## 0.666.0

- Program setup: the warm-up can match the day.
- Add an exercise to your own workout: the full list, grouped by muscle group.

## 0.665.1

- Action items tile: laid out like Tasks, so "+N more" fits.

## 0.665.0

- Do some extra work, the questions on Home, Add a part, Custom color, Usual time and the time pickers match the other pop-ups.

## 0.664.1

- Tell me when, Save address, Recover this phone and Timer settings open as pages.
- The day log on Summary opens as a page instead of sliding up.
- Reward name and Swap today with match the other pop-ups.
- Picking who and where in Notifications, Add a lift, and Saved workouts use the full-screen picker.

## 0.664.0

- Add and Edit transaction, the Other day picker in program setup, Lifts for the next cycle, Not done lately, Done once and the endurance detail open as pages instead of pop-ups.

## 0.663.2

- Pop-ups are nearly full width and as tall as the screen allows, so they only scroll when the content is longer than the screen. The fixed height caps in the money, program setup, next-cycle lifts and workout chart pop-ups are gone.

## 0.663.1

- What's next: "New plan · starts over" reads "Switch program". Switching after a finished cycle starts from the raised training maxes (web 0.905.1).

## 0.663.0

- Program setup: an other day can hold several adds (Core + Isometric, Arms + Mobility). Each shows as a row with ×; + Add another, up to four. Needs web 0.905.0.
- Mobility picks several routines, numbered in order, and rotates them one a week.

## 0.662.4

- The Chores tile turns green when you finish a chore on a day with none assigned to you, such as an up-for-grabs one (server 0.904.5+).

## 0.662.3

- Game time (server 0.904.4+): an Ally session cut to its screen time shows when the game was open and the time counted ("open, 2h 53m counted"), pale and outlined on the day's bar, instead of made-up start and end times.

## 0.662.2

- Barbell and EZ bar sets in a pair or circuit (Alternate sets, rounds) have the plates button, as they do on their own; it was a blank space. The calculator opens on the EZ bar for an EZ bar lift.

## 0.662.1

- Ice time: a section's session count stays on one line ("7 sessions", never "7 sessio ns"); a long name wraps to a second line instead. The 0.644.1 fix had not reached the repository.

## 0.662.0

- Game time goes back in time (server 0.904+): a person's view steps to last week and earlier with the arrows or a swipe on the chart, with the week's total, daily average, change from the week before, each day and the top games.
- Tap a day for when they played: a 24-hour bar and each session's start and end time, game and device, and "cut at screen time" where the Ally was capped.

## 0.661.0

- Lift more (server 0.903+): once the day's lifting is done, a card offers three more lifts for that muscle group. Untick any you don't want and Add puts them on the day as "More chest"; Back, Arms and the others are a tap away, and Not today puts it away.
- Your plan has Extra lifts: each muscle group's list for Lift more, edited in place, with Back to defaults.
- The Arnold split and PHAT come from the server's program list, with nothing more needed here.

## 0.660.2

- Game time: long game names wrap instead of squeezing the time.

## 0.660.1

- Plan on Action items opens Plan what's next.

## 0.660.0

- USMC HITT (server 0.902): each day's session card opens from Conditioning. Tick off prep and drills, log the lifts, run circuits on the timer, then Finish.
- Setting up HITT lists the gear you don't have yet; stand-ins until you add it.

## 0.659.0

- Simple & Sinister's Start (server 0.901): swings then get-ups on the clock, a set every 30 seconds then every minute, hands switching each set, a minute's rest between. Each set is ticked as its time runs out; Stop keeps what was done.

## 0.658.0

- An empty Conditioning day suggests a workout from the rotation (server 0.899): the one done longest ago that your gear allows, 30 minutes or less, not the same kind as last time. Start opens it; Another, Generator and Create new are still there.

## 0.657.1

- Fixes 0.657.0's build: the holiday icon's drawing used a call the compiler couldn't find.

## 0.657.0

- On a holiday turned on in the calendar, the home greeting is the day's own ("Merry Christmas, Alex!") with its icon in the holiday color, or your own uploaded picture (needs web 0.897.0).

## 0.656.0

- Lifts done together get one card on the day's list, named for them ("push-ups + pull-ups"), with a line per lift and one Logged when all are done; more than three use the group's name.

## 0.655.0

- Program lifts that go together open together, in order (needs web 0.894.0): 5/3/1's two assistance lifts alternate a set of each, 5/3/1 for Beginners' assistance goes round by round, and Odd squad's density pair alternates sets of 5 with a countdown whose Round done logs and ticks 5 of each.

## 0.654.0

- Arms pairs and circuits are laid out in the order you do them (needs web 0.893.0). Arms days (all but Heavy barbell) alternate a set of each pair, and the five circuits go round by round, with the next set highlighted. Timers now log and tick the sets they time instead of only filling them in.

## 0.653.0

- Build only: Gradle 9.9.4 (was 9.6.0). No changes in the app.

## 0.652.0

- McGill Big 3 runs one exercise at a time (needs web 0.890.0): curl-up 6, 4, 2 switching the bent knee every hold, then side plank (the set on one side, then the other), then bird dog (switching sides every hold). Start begins at your first open set, the timer face says less, and McGill sets have no remove or Add set.
- A timed hold done a side at a time ends with one Done button on the last side, in place of Done and Finish.
- Fixes 0.651.0's build: its Other training label clashed with a name on the Programs screen.

## 0.651.0

- Workout days shows only the lift groups: Arms, Back, Chest, Core, Deadlift, Full body, Legs, Shoulders. Lower back counts as Back. Weighted holds, slams and club swings no longer get a color each; on Progress they're together under Other training, after the lift groups.

## 0.650.0

- McGill Big 3, done McGill's way (needs web 0.888.0): every rep is a 10-second hold in a 6-4-2 pyramid, round by round. Start on the core day runs it: each hold counted down (curl-up left knee bent then right; side plank and bird dog left and right in turn), a short reset between holds, a rest between rounds, and the holds done fill the sets. Stop any time and what you held is kept.
## 0.649.0

- Bible: Choose a plan. Pick a ready-made reading plan (Chronological, Order of Writing, Straight Through, Daily Genre, Four Tracks, Whole Bible in 5½ Months, Monthly New Testament), who it's for (parents can start one for the family), a start date and reading days. Dropping a day asks whether to extend the schedule or stay within it. Needs server 0.887.0.

## 0.648.0

- Bible: your progress shows lifetime totals (books and chapters read), counting the family plan and any reading history. Log reading has "Log a passage" for something read outside any plan, on any day: it counts toward times read and never changes your plan. Needs server 0.886.0.
## 0.647.0

- Simpler underneath: the old-server fallbacks went (the single-plan workout payload, the one-time task reminder, the co-op carried goal, the companion's egg cap, the chores tally) and the lighter-day answers the server no longer offers. Server 0.884.0 requires this build or newer.
## 0.646.0

- Swap day: today's workout page has Swap day, listing the later days this week not yet logged with their workouts (a game day marked). Picking one trades the two days for this week only; "Swapped with … · Undo" puts them back. Works on a rest day too. Needs server 0.883.0.
## 0.645.0

- Log workout: a missed workout is its own entry above today's, tinted red ("Mon Dec 21 · logging late"), with its parts and progress, and counted in the day's workouts. Opening it shows only that day's lifts; today's workout no longer has them underneath.
- Routines: Warm-up can be added to today as a second warm-up with its own card (Start still runs one right away). Needs server 0.882.0.
## 0.644.1

- Ice time: a section's session count stays on one line next to "Sign up"; a long section name wraps to a second line instead of the count breaking letter by letter.
## 0.644.0

- Plan what's next: under Continue, Change lifts picks next cycle's companion lifts (and their sets), with the same choices as the setup. Main lifts, days and training maxes stay. The program card shows "Next: cycle 2 · 2 lifts changed". Needs server 0.879.0.

## 0.643.9

- A queued change goes out as soon as the server is back, or the network returns, instead of waiting out the retry back-off from 0.643.8. Only the background check waits.

## 0.643.8

- A saved change the server keeps failing no longer holds up everything queued behind it: tries back off to every 10 minutes, and one the server errors on (500) for about 45 minutes is dropped. A server that's down or restarting is never a reason to drop.
- The Find screen and the workout day's Concept2 check only run while they're on screen.

## 0.643.7

- An SOS on a weak signal is sent once at a time, so the family is alerted once.
- Switching Share my location off (or losing location permission) reaches the family even if the phone is offline at that moment: it waits for a network and retries.
- Taken off Family map: the phone turns sharing off and says why, instead of running GPS all day for nothing.
- Needs server 0.877.0 (greyed "Sharing off since …" on the map).

## 0.643.6

- When the phone changes person or server (or is forgotten), location sharing, an SOS, a trip, reminders and the home-screen widget's tasks stop and are cleared; unsent location points are capped at the newest 5,000.
- A paused walk, run or ruck turns GPS off; about 50 steps resume it (with a buzz); one paused 3 hours is finished, waiting to be saved.
- Completing a task from a notification gives up when the task is gone or after 5 tries, and is queued once per task.
- Location sends one batch at a time; the widget refreshes once after a burst of changes and empties while logged out; the altitude sensor is let go after an SOS; the stall check only runs while the app is on screen.

## 0.643.5

- Notifications: shown, then confirmed to the server (server 0.876.13), so one lost on a dropped connection comes again; a ping during a check gets one more check.
- Sync runs fetch tomorrow's Home only on the 2-hour and midnight runs.
- Offline queue: a change the server keeps refusing (403) is dropped after 5 tries; a queue refused for sign-in retries every 5 minutes, not every 15 seconds.

## 0.643.4

- Hold and conditioning timers show Get ready on their own screen before Start (like the warm-up timer); side-at-a-time holds also show the time to switch sides.

## 0.643.3

- Pause workouts: a pause can start up to 30 days back ("Add pause"), for when you were sick and didn't pause. Past ones are listed with Remove. With server 0.876.7, a program's weeks hold through a pause.

## 0.643.2

- Weight calculator: your plates load heaviest first, so a 45 put on for one set stays on for the next (server 0.876.6 does the same).

## 0.643.1

- Programs loads in compact form (server 0.876.3+): each movement once, filled back into every slot on load.
- Slow-call notes in Diagnostics split the wait into "server" and "network" using the server's own timing, so a weak signal no longer reads as a slow server.

## 0.643.0

- A drive nobody is watching sends only the fixes that shape its path: a turn, every 400 m or 30 s, and anything slow. About a third as many points on a city drive. With Family map open (or an SOS), every fix still goes.

## 0.642.1

- Suggestion cards (like Game today) are white with a green edge and stripe, so they stand out from the page.

## 0.642.0

- Plan what's next (server 0.875): in a program's last week, the Workouts card and Action items offer it. Continue, the Max test week, or another program set up now ("Plan it"); it starts by itself the day after the cycle ends. Continuing still asks you to confirm the raises at the end.
- A 7th week set to a TM test gets a note and "Make it a deload" when you plan a Max test week.
- A cycle that ended with nothing planned opens What's next when you open Workouts (once a visit).

## 0.641.2

- A game you said you didn't go to shows "You didn't go" with Change instead of asking again; its warm-up is hidden.

## 0.641.1

- Workouts tile: a skipped workout is grey and says Skipped (server 0.874), never green.

## 0.641.0

- A skipped exercise on a past day says "skipped" with Undo, and its sets are greyed out, instead of "logging late".
- A superset or block that's all skipped isn't shown as late either.

## 0.640.1

- Fixed bursts of slowness: each refresh request from the server queued its own background refresh, and a phone that had been idle ran dozens at once. Now one waits at a time. Pairs with server 0.872.1.

## 0.640.0

- Leaving a screen no longer cancels a save that's on its way: it finishes in the background.
- Reading: a save shows as done once the server has it, without waiting for the list to reload.
- The Reading tile stays while you have unfinished books with no goal, showing how far through each is. Needs server 0.872.
- Slow server calls are noted in bug reports (how long it waited and how long the server took).

## 0.639.0

- Action items tile: Shopping lists shows totals (4 items · 3 stores), or the store's name when there's one.
- Action items: tapping a store opens Shopping with just that store, a Shop button for it, and All stores. Adding an item there puts it on that store.
- When someone else is shopping, Action items says so where Go shopping was; Go shopping stays below while another store is free. Needs server 0.870.

## 0.638.0

- Max test week is now its own one-week program: pick it like any other, choose the days (or skip a test), see and swap the lifts after each test, and set the off days.
- When the week ends (or every lift has its single), What's next shows your results: use each best (training max at 90%) or keep your training max, then pick your next program.
- The 0.637 "Max test next week" add-on is gone; What's next offers the Max test week instead. Needs server 0.869.

## 0.637.0

- Max test week: when a cycle ends, What's next can offer a max test week before the next cycle. Each main lift works up to a heavy single; the rest of the day stays, a little shorter.
- After the test, a results card lets you use each lift's best (training max at 90%) or keep your training max. Needs server 0.868.

## 0.636.0

- Weight calculator: your own bars, and only the plates you own (in pairs, no fractional plates). Loading a set's weight picks the closest you can make. Needs server 0.867; with no plates entered it works as before.

## 0.635.1

- Build fix: the setup's finishers had no declared type.
- The training-max check after week 1 is gone (not part of 5/3/1).

## 0.635.0

- Starting a new program: a Weights step (in place of Maxes) shows every lift's week-1 sets and weights, where each number comes from, and how it moves on. Change a training max or starting weight and the sets follow. Needs server 0.866.
- Finishers on lift days carry over to the new program's days.
- Accepting a training-max check on a movement reloads its sets.

## 0.634.0

- Timed sets each have their own timer where × was (a long press still removes the set). One run is one set: a get-ready, the hold, then it ends and fills that set's time to tick. It never runs on into the next set. The Timer button at the bottom times the next open set the same way.
- A side-at-a-time hold (an overhead kettlebell hold, a side plank) shows each set's two sides joined as one card with one timer: get ready, first side, switch, second side, done.
- Weighted holds: "Last time 40 lb · 45 s", and the weight fills in like the time (last time's, else your newest weight for it). Needs server 0.864.
- Get ready and switch sides show in their own color on the floating window, and in the ring's numbers, instead of the number color you picked.
- In the background, the notification follows each get-ready, switch and part change (Core, Isometric, warm-up and Conditioning timers), and clears when a timer finishes.

## 0.633.0

- Action items → Shopping: each store row taps through (chevron on the right) and opens Shopping at that store's list. "List" and "Open list" buttons are gone; Go shopping stays.
- Back goes where you came from: a link from one page to another section (Action items → Shopping or Money, "See all" on Chores and Tasks, Bible plans, Workouts → Calendar or Family map, Hockey → Calendar) now stacks on top, so Back or a swipe returns to that page instead of Home. The menu still starts over from Home. The menu's highlight follows the page you're on after Back. No server change needed.

## 0.632.0

- A movement's page shows how last time felt after the date: "Last: Dec 1 · Solid". Needs server 0.862.

## 0.631.1

- The "% over your recent top" note shows once, on the first set over it, and goes away when that set is ticked. No server change needed.

## 0.631.0

- Notifications → Family map: Finished drives, from everyone or picked people. Each shows the person's name and picture with "Completed a 5.2 mile drive · Top speed 48 mph". Arrive/leave notifications show the person's picture too. Needs server 0.859.

## 0.630.0

- Share my location: stopped somewhere that isn't a zone, the phone holds its spot (indoor drift of 30-80 m no longer moves the dot or starts a "move") and sends one point every 5 minutes instead of about one a minute. Leaving still shows at once: steps, walking speed or driving, or a jump of more than 100 m. No server change.

## 0.629.0

- Action items tile: a Shopping lists row, Costco (8) · H-E-B (3), under what needs you; a parent's tile always keeps it in view. Needs server 0.858.

## 0.628.1

- Home tiles keep the light border in their own color, and the face gets a hue again when done (light green), overdue (light red) or paused (light grey).

## 0.628.0

- Home tiles are white with a light border in each area's color, whatever their state (done is the green check, overdue the red count). Action items is royal blue. No server change needed.

## 0.627.0

- Cardio: Best split says "1,000 m+", shorter rows are hollow dots, and rows add Best by distance and Best by time.
- Action items: no explanatory text on the rows; a calendar button changes the family goal's day; each store's list size when no one's shopping it, with List.
- Goal page: parents fix a reward's name with the pencil, before or after it's picked. Needs server 0.856.

## 0.626.0

- Action items page in the check-off style of Bible, Chores and Tasks. Questions: tap the check for Yes (a sport then shows the how-hard slider under it; a class shows its work fields), or the red pill for No (Didn't go / Missed). Family goal: checks off once its day is over; Not yet picks a new day; a tie lists the ideas to tap. Money: Review. Shopping: Open list and Go shopping. "All caught up" when empty. Needs server 0.855 for subscribed events' given names.

## 0.625.1

- Fix: 0.625.0 didn't build (Go shopping's flag and the Action items link were wired in the wrong function).

## 0.625.0

- Action items has its own page, like Chores and Tasks: a card per kind. Family goal: pick a tie, Plan it, Open, or once its day is over We did it or Not yet (pick a new day). Questions: Answer. Shopping is always there, with Go shopping (opens Shopping with the store picker up). Money: Review.
- The Action items tile is always on Home (Nothing waiting when empty), opens the page, and shows two items like the Tasks tile, then "+N more". Needs server 0.854.

## 0.624.0

- Home: the Action items tile has no count badge (it cut off the name). Each item is on two lines like the Tasks tile: what, then when or what's wanted. Two fit; past that, one and "+N more". The family reward shows as Family goal (needs server 0.853).

## 0.623.0

- Add cardio: each kind gets its own way in. Jump rope, Bike and Other have a timer (Steady, Intervals or Stopwatch) that saves the time when it ends; Bike fills in the time and asks for the distance. Run, Walk, Hike and Ruck have Start (GPS tracking). Typing it in is under "Or enter it". The last kind and each kind's timer are kept on the phone. Row is unchanged. No server change.

## 0.622.0

- Home: every tile is one standard size, never smaller or bigger. To fit, tiles list less: Workouts shows two (or one and "+N more"), Reading two books (or one and "+N more"), other task tiles three (or two and "+N more"), and Chores shows one box (Your turn first) with the rest as a count.
- No server change.

## 0.621.0

- Home: every tile is the same height (the tallest one's), so the rows line up. Action items moved to the last tile. No server change.

## 0.620.0

- Family reward events show a gold trophy in the calendar, agenda, Home schedule and event details.
- Summary: a gold count of family rewards done on the Family goal card.
- Home schedule and agenda: an event for the whole family says Everyone instead of listing each name. Needs server 0.852.

## 0.619.0

- Family reward: Pick, Plan it and We did it moved to the parents' Action items (a row that opens the goal page). The Home card shows only where things stand.
- Your plan: Rebuild with Build my plan, starting from the plan you have. Needs server 0.851.

## 0.618.0

- Bible → All books: an Old Testament / New Testament switch, one testament at a time, opening on the one you're still reading. The section bars come from the server (0.850 keeps a section full when only one of its books was read again).

## 0.617.0

- HIIT and CrossFit cards and the workout picker show Your best next to Your last (the household best stays on the web). Needs server 0.849.

## 0.616.1

- Goalie splits setup: the short session is called Split holds (was Practice). Session names on the day come from the server (0.848.1).

## 0.616.0

- Saved plans: Export for AI makes the text to copy or share into an AI app; Import from AI takes its pasted answer and shows the notes, plan, parts, new movements and anything to check before Replace or Add. Needs server 0.848.

## 0.615.0

- Fixes 0.614.0's build: Build my plan's request is now `PlanBuildRequest` (the conditioning builder already had a `BuildRequest`), and it uses the shared `MONDAY_FIRST`.
- Cardio programs: Your plan → Parts → Cardio asks whether to follow Couch to 5K, Aerobic base or any cardio, then where it fits. The day's card names the session due. Needs server 0.847.

## 0.614.0

- Build my plan: goals, your week, what goes in, where it fits. Kairos suggests a program and the parts that go with it, with the reason for each; change any count, then set up the program's lifts and starting weights, and the whole plan goes in. Needs server 0.846.
- Workouts' No plan yet card, the invite and the home invite open Build my plan; Pick a program is beside it.
- Changing to a new program keeps the rest of your plan: its Other days start from what each day holds without the old program.

## 0.613.0

- Your plan: the Stretching card is now Parts, listing what your plan is made of with each part's days. Change opens a part's "where it fits"; nothing else in the plan moves.
- + Add a part: Core, Arms, Isometric, Cardio, Conditioning, General stretching or Goalie splits, with Kairos's suggested days and the reason. Needs server 0.845.

## 0.612.0

- General stretching: Your plan → Stretching now has a second row. Ten-minute routines that rotate through the body, on the days Kairos suggests (two beside Goalie splits, three on their own). On a splits day they leave the hips alone. Needs server 0.844.
- Tapping a General stretching day in the plan opens its setup for the whole week, like Goalie splits.
- Goalie splits' setup mentions that hockey on your calendar moves a long session; the move itself comes from the server.

## 0.611.0

- Goalie splits: Your plan → Stretching → Set up. Kairos proposes a role for each day of your week (two long sessions, practice on most other days, rest days off) with the reason, and you can change any day. Its sessions log like Core or Isometric. Needs server 0.843.

## 0.610.0

- Chores page: round checks on every row. Always-open chores show today's count inside the circle, in their badge's color.
- Your turn: a shared chore you did longest ago gets a red card on the page and a red box on the Chores tile; other up-for-grabs chores stay amber. Needs server 0.842.

## 0.609.0

- Home: the Tasks tile shows two tasks, then "+N more", so it's never taller than the tile beside it.
- Chores tile: an up-for-grabs chore sits in an amber box with a hand and "Up for grabs".
- Workouts paused: the tile stays, grey with a pause badge, saying until when and why. Needs server 0.841.

## 0.608.1

- Home: the Tasks tile is the same size as the others and looks like the Workouts tile: small dots, the same spacing, three lines at most (two and "+N more" past that).

## 0.608.0

- Chores and Tasks (from their home tiles) now look and tick like Today's reading: big round checks, tap anywhere on the row, late items in a red "to catch up" box inside Today, and "All chores ›" / "All tasks ›" for the full lists.
- The Tasks tile opens the new Tasks page (today, late, upcoming) instead of everyone's task list.
- Home: an odd last tile stays its normal size instead of stretching across. Needs server 0.840.

## 0.607.1

- Home: tapping the Tasks tile opens Tasks, where they're checked off, like Chores and School. The tile only lists them now.

## 0.607.0

- Tasks: a due time and up to five reminders (At the due time, 15 minutes, 1 hour, 1 day, 2 days, 1 week before, or Custom). With no time, reminders go by day: "On the day at 8:00 AM", "1 day before at 7:00 PM". Old "Remind me" times carry over. On a repeating task a reminder can't reach back past the one before.
- Reminder notifications say when: "Due in 1 hour · 7:00 PM", "Due tomorrow", "Due now"; events "In 1 day · Sat 3:00 PM", "Starting now", "Tomorrow · all day". A reminder missed while the phone was off shows once (the latest) while it's still ahead. Ticking a task off early cancels its other reminders.
- Home: the Tasks tile shows late tasks, today's, then upcoming, each with when it's due. Needs server 0.839.

## 0.606.0

- Home: an Action items tile, first among the tiles, lists what's waiting on you: questions after a class (new in the app) or a sport, money to approve, a new school term, a shopping run. Questions open a pop-up one at a time. The loose money and sport cards are gone. Needs server 0.838.

## 0.605.6

- Log workout: in a workout opened from Today's workouts, the top back arrow goes back to Today's workouts (it went home), the small "Today's workouts" link is gone, and the week strip and date picker are off (that page is only that workout).

## 0.605.5

- A fuzzy location fix followed seconds later by a good one no longer reads as a burst of speed, so a parked phone isn't called driving.

## 0.605.4

- Timers: tap anywhere on the timer to press its main button (start, switch, finish), and bigger buttons.
- Every timed hold (Isometric, Core, a lift day's holds) runs set after set with the get-ready and the time to switch; holds done a side at a time say Left/Right.
- Location sharing sends only the phone's measured speed, never one worked out from a jump between fixes (that made a parked phone read 100 mph).

## 0.605.3

- Fixes the home-screen widgets stuck on a spinner, and background jobs (the notification check, Done from a reminder) not running, since R8 was turned on in 0.603.0.

## 0.605.2

- Movements done a side at a time (suitcase and overhead carries, side planks, single-arm moves) say Left side or Right side on each set, in the timer's order.

## 0.605.1

- Due dates read Dec 30, 2026 on tasks (including next due, which was 2026-12-30), reading goals and Bible plans. Near, repeating ones leave off the year: school, chores, workout rotations, Bible days and the family goal say Dec 30 (school and rotations said 12/30).

## 0.605.0

- Family goal: voting ends on a set day and the most votes wins on its own; a tie asks a parent. Earned rewards stay under Still to do with Plan it (day, time, family calendar) and We did it. Past rewards shows each month's winner, votes and how it ended. Home shows one state at a time. Needs server 0.830.

## 0.604.4

- Home's Reading tile shows the % of the current goal read again.

## 0.604.3

- Reading: a book's bar shows this goal's pages read (2 of 25 is 8%), and home shows pages left. A goal whose date has passed says how far behind and asks for a new goal.

## 0.604.2

- Fixes the 0.604.1 build.

## 0.604.1

- Fixes the 0.604.0 build.

## 0.604.0

- Bible: the home tile shows today's reading and how many days to catch up, and opens Today's reading — one card per plan, with missed days and Mark all read.

## 0.603.6

- Cardio chart names every color in its bars.
- Repeating tasks show their next due date.

## 0.603.5

- One "Time to switch" for every timer: the warm-up timer, the each-side timer and ⚙ Timer settings all use the same setting, for switching sides and moving to the next step. "Pause between sides" is gone.

## 0.603.4

- Warm-up timer: "Rest between steps" is now "Time to switch", and it covers switching sides too. Picking 3s gives 3s at every switch.

## 0.603.3

- Share my location: the every-30-minutes "still here" from a zone is sent the moment it's made, so Family map doesn't go up to an hour without hearing from you at home.

## 0.603.2

- Summary: today's square is filled right up to its border.
- Diagnostics reads normally again after 0.603 (session and error names).

## 0.603.1

- Fixes 0.603.0 closing as soon as it opened.

## 0.603.0

- A smaller, quicker app: the release build now leaves out library code Kairos never uses. Nothing should look different.

## 0.602.0

- Family map stays loaded while the app is open: going back to it shows the map straight away, then it catches up. It stops refreshing while you're elsewhere, and lets go 10 minutes after you leave the app.

## 0.601.2

- SOS: I'm safe and the alarm's Stop need the phone unlocked (PIN or fingerprint), so someone else holding a locked phone can't end them. Starting an SOS still works from the lock screen.
- A silent SOS can now be ended with I'm safe from the app; it still shows nothing over the lock screen.

## 0.601.1

- Fixes the 0.601.0 build (alarm screen flash).

## 0.601.0

- SOS: tap SOS in the Family map title bar (or the Quick Settings tile) and hold for 3 seconds. A 5-second countdown, then your family gets an alert and your exact location. Silent sends without any sound or screens.
- During an SOS the phone sends fast for 5 minutes, slows while still and speeds up the moment it moves; slower again on a low battery. I'm safe ends it.
- Parents: an SOS alert opens Find — an arrow and distance to their phone, Directions, the alarm on their phone (choose siren, flashlight, screen flash, vibrate), more time, and Found.
- Share my location: let SOS alerts ring through Do Not Disturb, and add the SOS tile to Quick Settings.

## 0.600.0

- Turning off Share my location on a child's phone, or taking away its location permission, tells the parents right away.
- Coming back to the app checks for an update (at most every 15 minutes).

## 0.599.0

- Family map: the page no longer stretches or slides when a swipe at the edge reaches the end.

## 0.598.0

- Track and backpacking trips use the phone's barometer: climb, descent and elevation now, live, with grade and climbing pace. Works with no signal.
- The summary shows the elevation profile, highest and lowest points, steepest stretch and climbing pace.
- Recent workouts: tap a walk, run, ruck, hike or trip day to see its elevation.

## 0.597.0

- Live lasts 3 minutes per check instead of 10, and only while someone keeps Family map open.

## 0.596.0

- Share my location goes live while anyone has Family map open: positions every 10 sec for 10 minutes, then back to saving battery. At home it just checks in, no GPS.
- Walking is never held back: sent every minute, every 30 sec in a zone set to track inside. Only driving is batched.
- The status shows Live and whether this phone batches (after a drive).
- Uses locations other apps ask for, at no extra battery.

## 0.595.0

- Share my location saves battery and data: GPS is off at Home and in other zones until you leave, and stays light when you're stopped somewhere.
- Walking outside records a close path (every 10 sec) for stores and trails; driving records every 50 m.
- A walk from home that goes on 10 minutes asks "Walking? Save it as a workout" with the path so far.

## 0.594.0

- Settings → Share my location: this phone sends its location to Family map itself, no Home Assistant needed. A checklist sets up what Android needs, then one switch.
- It tells still, walking, running, riding and driving apart from the phone's own step and motion sensors and GPS, and records every 10 sec on the move, every minute otherwise, every 5 min when settled.
- Starts again by itself after a restart. Points wait on the phone when there's no signal.

## 0.593.0

- Updates: checking no longer gets blocked when several phones check at once.
- Updates: if a check fails, the Update page says why.

## 0.592.3

- Home: each book shows % of the way to its goal; once a goal date is missed, the pages left, in red.

## 0.592.2

- Reading: red only when a goal's date has passed short of it; otherwise pages a day just says what's needed.
- Reading: the bar shows how close you are to the goal's page.

## 0.592.1

- Timers: a change in ⚙ (pause between sides, get ready) now applies to the timer that's open, not only the next one.

## 0.592.0

- Tracked walks: after Save, if Home Assistant saw you leave before Start or get back before Stop, you're asked whether to fix the walk.

## 0.591.1

- Home: the Reading tile keeps to pages a day; how far behind is on the Reading page, so tiles stay even.

## 0.591.0

- Reading: books with goals show pages a day to finish on time, catch-up included.
- Reading: red when behind steady reading for today, with how many pages behind.
- Reading: the bar only grows as you read; a tick marks where on pace would be today.

## 0.590.0

- Add readings: whole books in one tap.
- Add readings: a pace — chapters a day (different on some days) or finish by a date, on days you pick.
- Add readings: even the days out by verses, so short chapters share a day.

## 0.589.0

- Your plan: rotation days read "Arms rotation", with "Up now: Dumbbell pump · 2 of 7".

## 0.588.0

- Log workout: a workout on a day still to come opens as a preview of its sets and weights.

## 0.587.0

- Timer button: set up on the timer's own screen, types as tiles, Start runs it at once.
- Warm-up timer: Get ready can be set before Start.

## 0.586.2

- Home: a check you tap stays put; a slow refresh that started before the tap no longer puts the old state back.

## 0.586.1

- Pick lists (Assign a task, Add school work, Create a workout, Block builder, saved workouts) open over the page instead of pushing it down.

## 0.586.0

- Cardio page: activities as icon buttons, most recent first; past five, More opens a menu over the page with the rest (older ones under Older).

## 0.585.4

- Cardio and Conditioning: each week's bar shows its number; tap a bar for the week and its total.

## 0.585.3

- Home: the Family goal pill always says Vote, as on the web.

## 0.585.2

- Workout day: Family WOD is always a button; Log another drops Something else.

## 0.585.1

- Build fix for 0.585.0 (the timer settings).

## 0.585.0

- One timer everywhere: Ring or Full color (the Family WOD in Full color), a bar of rounds, now and next, and one ⚙ settings sheet. The each-side timer gets a get-ready and the floating timer.
- Workout day: Train (Start a…, Family WOD, Log another) and Tools (Timer, Routines, Calculator). Log another is a page of five choices.
- A free Timer: Stopwatch, Countdown, AMRAP, EMOM, Tabata or Intervals.
- Tracked walks, runs and rucks are listed with the day's workouts, with distance and minutes.

## 0.584.0

- Family map: swipe right to open the menu anywhere off a map, so History and other pages with no map swipe everywhere.

## 0.583.0

- Warm-ups: every step has an ⓘ with Watch how.

## 0.582.0

- Home: a day with two workouts keeps its list after one is done or skipped: the finished one green, a practice you didn't go to greyed out.

## 0.581.0

- Home: a started workout reads "In progress" in italics under its name instead of listing what's left; a finished one turns green.

## 0.580.0

- Workouts: a practice or game you said you didn't go to no longer counts in the day's "N workouts".

## 0.579.0

- Home: a workout's details on the tile are in a smaller font.

## 0.578.0

- Home: workout bullets are tiny, and each workout's details sit under its own name (server 0.805+).

## 0.577.0

- Home: workouts on the tile get small bullets, green once done.
- Chores: the get-ahead note is gone.

## 0.576.0

- School and Chores: late work is a red card at the top with the count, how far back it goes and what it's in. Tap it for the Late page, oldest first, filtered by class.

## 0.575.0

- Workouts: "Log another workout" sits under today's workouts, not at the bottom of the planned workout.
- Logging another workout now asks how it felt, like cardio and conditioning.
- The Log it page is on a white card, and the picked chip fills in.

## 0.574.0

- Home: with two or more workouts, each is on its own line with a ring (a check once done); the kinds go underneath. No times.
- Works with server 0.798 or later.

## 0.573.0

- Family map: a search button opens Places — find where anyone went, and confirm places once.
- One map-style button cycles map, satellite and terrain.

## 0.572.0

- Family map: swipe right on the people list to open the menu; the map stays put while the list scrolls.
- Family map history: a compact top with miles, top speed and stops; only the timeline scrolls.

## 0.571.0

- New area colors: Workouts deep crimson, Game time magenta, Ice time navy, Chores orange.

## 0.570.0

- Home: every book's reading bar is the same length, whatever its %.
- Works with server 0.788 or later.

## 0.569.0

- Every lift on a barbell or EZ bar has the plate calculator on each set instead of the remove X.
- Log with sets not done asks "Log with missed sets?"; Log saves the done sets and finishes the movement. The multi-movement workout screen asks the same.
- Needs server 0.791 for the calculator on bar lifts; works with 0.788 or later otherwise.

## 0.568.0

- The home page's top card is the greeting with a ring: date, greeting and area chips on the left, the day's progress as a ring on the right.
- Every tile is the same height. Tile titles are larger; the text under them is smaller.
- Workouts shows the lift as its main line, with the program and the day's extras under it.
- Reading shows each book's full title, then its bar with the % at the end — red when behind.
- The family goal is white with a light gold outline and a soft gold glow at the edges, with a Pick (or Vote) button when ideas are waiting.
- Works with server 0.788 or later.

## 0.567.0

- New home page: a greeting with the day's progress and a chip per area, then the areas as tiles two across (an odd one spans the row), the family goal, and today's schedule.
- A tile turns light green with a check when its part of the day is done, and light red with a count when something's overdue. Tap the Bible tile to mark it read.
- Works with server 0.788 or later.

## 0.566.0

- Grey work and trips on the calendar have dark grey words.
- Summary is gold; the family goal card has a gold outline.
- Book reading's icon is Reading's color.
- Works with server 0.788 or later.

## 0.565.0

- Work and backpacking events sit behind the day, striped, so other events go on top at full width.
- Others' events show whose they are; your own don't.
- A work feed's own title shows in the event's details.
- Needs server 0.788.

## 0.564.0

- Start a… (was Go for a…): Backpacking trip opens the calendar's New event on the Backpacking type.
- On trip days the trip tile leads the Train tab: Track or Pause, Camp or Hike, Finished on the last day, Map and Trip.
- Family WOD shows only on a day that has one.
- Home cards have their section's color on the left edge.
- Needs server 0.787.

## 0.563.0

- Workouts has two tabs: Progress and Train. Train has the plan card and the buttons in three groups.
- The plan card's buttons are one row with icons; its week starts on Sunday and long day names fit.
- Back from a Workouts button returns to where you were.
- Saved plans sit on white cards.
- Needs server 0.786.

## 0.562.0

- Logging a movement returns to its workout, not the day's list.
- The plan card says Program with its name and week, and its actions are buttons.
- Needs server 0.784.

## 0.561.0

- 5/3/1's 7th week: pick Deload or TM test when it starts.
- A lift's page shows the program, week and cycle without the "Today" sets line.
- Needs server 0.783.

## 0.560.0

- "Color", not "colour", in Settings and the workout timer.

## 0.559.0

- Backpacking trips use this phone's GPS: turned on when you start a trip or say Yes to "Hiking today?". It saves battery (a fix every 30 seconds hiking, less at stops and camp), keeps points with no signal and sends them when it can.
- "At camp for the night?" in the afternoon once you've stopped.
- After a trip, Workouts shows its summary: miles, time hiking, feet up and down.
- Needs server 0.779.

## 0.558.0

- Walk, Run, Ruck and Hike each open a Start page first (Ruck asks the pack weight).
- Go for a… → Backpacking trip: pick the day you're back and Start trip. It goes on the calendar; each day's hiking is logged from Family map as that day's workout.
- On a trip, Workouts shows the day and miles so far, and asks "Hiking today?".
- Needs server 0.778.

## 0.557.0

- Workouts: Go for a walk, run, ruck or hike. Tap the new tile next to Log workout, or Additional on today's workout, or long-press the app icon. The time, distance, pace and route are tracked while you go, with a notification you can Finish from. Pause asks first.
- Finish shows the summary: Save, Resume or Discard. A saved one counts as its own workout that day and shows on Family map History.
- Saved plans moved to the plan card.
- Needs server 0.777.

## 0.556.0

- Your reminders on any event: tap to change them, or turn them all off to mute that event for you.
- Reminders set on calendar subscriptions now actually go off.
- An event's reminders go to everyone on it; "Remind me" is gone from the event form.
- Your default reminders follow you to a new phone.
- Needs server 0.774.

## 0.555.0

- New optional alerts: your turn on shared chores (each morning), family workouts you're in, and for parents money and suggestions waiting for approval.
- Tapping one opens the right page.
- Needs server 0.773.

## 0.554.0

- Calendar reminders split into My events, Family events and Others’ events I’m on.
- Changes made on the web or another phone reach this phone right away: reminders reschedule and screens refresh.
- Optional alert when someone gives you a task.
- Needs server 0.772.

## 0.553.0

- Settings → Notifications: choose your own calendar reminders, task alerts and Family map arrive/leave alerts; they follow you to a new phone.
- Parents: alerts when a child drives over a speed you set, their phone stops updating, or its battery runs low.
- Quiet hours for Family map news.
- Needs server 0.771.

## 0.552.0

- Places is now called Family map.
- Needs server 0.766.

## 0.551.0

- Places: moving the map and scrolling the list no longer pull out the menu.
- Needs server 0.762.

## 0.550.0

- Places: everyone on the map, with tracks and each person's day.
- Notifications when someone arrives at or leaves a place.
- Needs server 0.762.

## 0.549.0

- Endurance days in Other days: Long steady, Intervals, or circuits to rotate.
- Finishers after the lifts: Core, Holds or Carries on each lift day.
- What's next: a missed + set drops the max 10%; a lift that felt too hard holds.
- Needs server 0.754.

## 0.547.0

- Rest days get a moon on Workout days (a rest on a workout day) and in This week (a day that ended as a rest day). A missed day stays blank.
- Setup's Other days: Core, Arms, Isometric, Mobility, Stretching and Strength open their own window to choose the workouts, routine or movements.
- Needs server 0.753.

## 0.546.0

- Plateau card under the plan card: two or more main muscle groups with no new best in 4 weeks. Try a program (preview), Light week, Swap the movements, or Keep going.
- Needs server 0.752.

## 0.545.0

- A day always opens on its workouts, even with one.
- Finished workouts read Complete, sport events Logged · minutes. Did you go? waits until the event is over; a day to come shows no progress.
- Logging late shows only while the day is still open.
- Set a time left the day page; Usual workout time stays in Settings.
- Needs server 0.751.

## 0.544.0

- With two programs on a day, each is its own workout: its own card in Today's workouts, its own progress, and Skip for just that one.
- Needs server 0.750.

## 0.543.0

- Two programs at once: Add program on the plan card or in Programs sets one up beside the first (its own days, lifts and weights; a third asks first). Each has its own What's next, Change movements on Your plan, and End.
- Needs server 0.749.

## 0.542.0

- Program setup asks about the other days (Rest, Skip, or add Core, Arms, Isometric, Mobility, Stretching, Cardio, Conditioning or a muscle group), then Warm-up, Cardio and Finishers as their own steps and the week to review. Odd squad too.
- What's next at the end of a cycle: each lift's suggested raise, or Same, to keep or change; Continue or New plan. Until then the program's day asks first.
- A continued program shows its cycle, what went up on the plan card, and "↑ 5 from cycle 1" on the lift.
- Needs server 0.748.

## 0.541.0

- Workouts: the plan card shows your program or your own plan with the week at a glance, and Edit / Change / End. Edit opens Your plan, with the program's maxes and Change movements on top. Saved plans replaces the Edit plan button.
- Every program setup steps the same way; Odd squad now asks about warm-up, cardio and conditioning, and each can be left out. Rotation is now Rolling plan.
- Needs server 0.747.

## 0.540.0

- Cardio: each week's bar is split by type in its own colour, with sport in green, and each line this week has its colour. Hike and Walk are new in Add cardio.
- Home: on a day with two or more workouts the Workouts card shows "1 of 2 workouts"; a skipped one counts.
- Weekly training: the Planned line counts planned parts and sport events, saved each day from now on.
- Needs server 0.745.

## 0.539.0

- Fixes the 0.538 build: two names in the new workouts list clashed with existing ones. Same features as 0.538. Needs server 0.744.

## 0.538.0

- Workouts as blocks: a sport event from the calendar is its own workout with its own page (did you go, time and how it felt, its own warm-up). With two or more workouts on a day, Workouts lists them in time order until one is left.
- Your workout has a time: tap it on the day to change it for that day; usual times per weekday in Settings → Workouts.
- Weekly training counts workouts and parts, with Core and Isometric of their own; warm-ups no longer count.
- Needs server 0.744.

## 0.537.0

- Every movement in a conditioning workout, a Family WOD and the core, arms and holds lists has its ⓘ with the how-to and Watch how.

## 0.536.0

- Summary: the week and month arrows are quick. Weeks you've seen show straight away, the week before is fetched ahead of time, and the family goal is loaded once instead of every time. Needs server 0.740.

## 0.535.0

- The side menu fits the screen without scrolling. Rows close up a little on shorter phones (never under 32dp), the logo bar is shorter, and the bottom is one row: you, the app version under your name, switch and collapse.

## 0.534.0

- The note now reads "Hollow hold was removed because it is in another workout today."

## 0.533.0

- A workout that leaves out a movement done earlier today says "Hollow hold was removed because it was already completed today." on its card and its screen.

## 0.532.0

- A movement on two workouts the same day stays on the first one. The later card shows it as "in Core" and no longer shows the first card's sets or how it felt. Needs server 0.736.

## 0.531.0

- Docs only: README, ARCHITECTURE and RELEASING brought up to date. No change in the app.

## 0.530.0

- Odd squad: a missed rep repeats that week's ladders (server side).
- Pull-ups, push-ups and dips show on the progress charts by reps.
- Parents can set the garage length in the Odd squad builder.
- Work-shift calendars draw like work shifts.

## 0.529.0

- Summary, last in the menu: the family goal and a week or month completion grid. Parents see everyone, kids see themselves. Tap a day for its log.
- Characters no longer shows the family goal.

## 0.528.0

- Workouts: Odd squad, set up by blocks: a muscle group a day, then A main lift in ladders, B a density pair, C a finisher. Edit it while it runs.
- Lift charts: Est. max with the training max, Top weight, Volume; sandbags and clubs by reps, density or time. A consistency row, and Holding or Last done in place of Flat.

## 0.527.0

- Workouts: on a day still to come, tap a movement to see its planned sets and weights (read-only).

## 0.526.0

- Bible: Start over moved to the bottom of Edit plan; the family's is on the web. Buttons are white.

## 0.525.0

- Bible: buttons replace the ⋮ menu; an All books page; Add readings in three steps (additional readings or insert into the plan); Start over asks whether to keep the plan or start a new one. Family import / export moved to the web.

## 0.524.0

- Bible tracker: tap the Bible, OT or NT card, or a section, to see its books. Milestones show at most five, rolled up.

## 0.523.0

- Bible: Start over in the plan ⋮ menu sets every bar back to 0%; times read and milestones are kept.

## 0.522.0

- Bible tracker replaces eras: times read per book, section, testament and the whole Bible, progress toward the next time, milestones and bests.
- Log reading has Reset for your manual reading.
- Add readings only offers Push back on a chapters-a-day plan.

## 0.521.0

- Bible: reading eras with a section chart against an earlier era and a count of full passes, for the family and your own plan.
- Plan ⋮ menu: Add readings (pick chapters or type passages; push back, add to days, or some of each), Import a plan, Export, Start a new era. Parents get it on the family plan too.

## 0.520.0

- Family goal: parents see who voted for each idea.

## 0.519.0

- Scan code on Set up and Reconnect: scan the invitation QR in the app. A new phone gets the server and the code in one scan.
- The workout card says "Remaining" for what's left.

## 0.518.0

- If the app closes during the tour, it picks up at the same step next time.

## 0.517.0

- A movement with sets still to fill in no longer shows Logged, and its workout doesn't either.
- The tour counts as seen as soon as it starts, so it never comes back on its own.

## 0.516.0

- Workouts: "Complete for today!" only when everything is done or skipped; once you've started, the home card shows what's left.
- App tour: the box appears in place instead of jumping, has an accent edge, and the Settings step opens the menu. Calendar and Reading wording updated.

## 0.515.0

- EZ bar lifts: each set has the weight calculator instead of ×, and the calculator starts on the EZ bar.

## 0.514.0

- Class approvals are gone. Add class has "No semester" for summer or break classes, and new subjects and semesters are added by a parent in the web admin.

## 0.513.0

- A guided tour of the app: the menu, every page and Settings. It shows once, and you can replay it from Settings › Help & about.
- Tips for new features after an update, which you can turn off in Settings › Help & about.

## 0.512.0

- Overdue chores have a light red tint in the chore list, including a missed chore's extra day.

## 0.511.0

- Switching a day's warm-up shows the list of warm-ups to pick from (Match the day and Rotation stay in the plan).

## 0.510.0

- Switch on a day's warm-up changes it for that day only; your plan and rotation stay as they are.

## 0.509.0

- Appearance: choose a background (Classic, Stone, Mist, Linen, Sage, Lavender, Blush or Two-tone) separately from the color, with a new Graphite color, and a live preview.

## 0.508.0

- Working up to a bodyweight target (like 5 × 10 pull-ups): each set starts from what you did last time, and the target stays at the top.

## 0.507.0

- Monthly tests show your last test, not your last workout: the plank, and the wall sit, dead hang and push-up hold (needs server 0.707).

## 0.506.0

- Game time shows the ROG logo for time played on the ROG Ally.

## 0.505.0

- A paused class shows "paused" and how many lessons are done (needs server 0.703).

## 0.504.0

- New passwords need at least 8 characters.

## 0.503.0

- Pop-ups across workouts, settings and sign-in now ease in like the rest of the app.
- Long pop-ups keep their buttons on screen.

## 0.502.0

- The Remaining sets −5 / +5 buttons are gone from logging a movement.

## 0.501.0

- Settings is reorganized: your profile on top, then Account, Look & feel, Notifications, Connected apps, Parents and Help & about.
- Devices (the phones signed in, with Revoke) and Sign out are now in Settings.
- Notifications and Default reminders are one page.
- Appearance is grouped into App, Home screen widget and Workout timer.

## 0.500.0

- The heat map ⓘ explains the heart's new colours (needs server 0.690).

## 0.499.0

- The body map pop-ups show how far a muscle has come since you started.
- The heat map ⓘ explains the new colours (needs server 0.689).

## 0.498.0

- Pause workouts shows a pause a parent set for you in Admin as "set by a parent".

## 0.497.0

- The body map pop-ups say why a group is its colour, under the week's sets.
- The app left open past midnight reloads, so today is today.

## 0.496.0

- Weekly training: Cardio is sky blue, Conditioning magenta and Sport green, so none matches a muscle group.
- The workout plan can have an end date; after it, no more prompts.

## 0.495.0

- Family WOD: one button — parents see New family WOD, everyone else Suggest one.
- Training maxes show on Programs but can't be changed there; they change at the end of a cycle.

## 0.494.0

- Pause workouts: pick the first and last day on a calendar; the range highlights.
- Workouts screen: Family WOD, Pause and Recent are buttons like Edit plan, showing what's on under the label.

## 0.493.0

- Workout days: three or more groups show as pie slices, however many. Tap a day for the list.

## 0.492.0

- One "+ Additional" button on the day: Conditioning, Family WOD, Strength, Cardio, Sport, Mobility, Stretching, Isometrics, or something else. Each opens its own page.
- Pull-up sheets are gone: picking a workout, the Generator, adding cardio, routines, swapping a movement and plan files all open as full pages.
- Conditioning: Build one is now Generator; Create new opens the HIIT/CrossFit create page.
- Workout days: a day with three or more groups shows a small tile for each one.

## 0.491.0

- Tap a day on Workout days to see what each colour was, with the movements.
- Family WOD: you're first in the list of people, and the day and workout sit on their own card.

## 0.490.0

- Family WOD and Pause workouts open as full pages.
- A new family WOD starts with nobody in: tap who's doing it. Workout names show in full, with ⓘ for what each one is.
- Pause workouts takes an exact first and last day, so you can plan one ahead. Vacation is a reason now.

## 0.489.0

- Family WOD: a day's shared workout shows at the top of the day. Join if you weren't put in; it never counts as missed.
- The Workouts screen shows the next family WOD, its board and past ones. Suggest one; parents set and approve them.

## 0.488.0

- Pause workouts from the Workouts screen when you're sick or injured, through a day you pick. End it early anytime.
- A paused day says so at the top, and shows as rest on the strip.

## 0.487.1

- Farmer, overhead kettlebell and plate pinch holds take the weight you held beside each time.

## 0.487.0

- Game coming with a leg day: the card can swap today with a later day this week. The day shows the swap with Undo.
- Sore spots come only from a workout's band-aid; the map shows them with Better, and nothing when nothing hurts.

## 0.486.0

- New day suggestions: a game today or tomorrow with leg work, a tournament week, adding a pull when pressing outweighs pulling, and "Is the plan too big?".
- "Pick days to drop" opens the plan editor; "Smaller program" opens the programs.

## 0.485.1

- Fixes the 0.485.0 build.

## 0.485.0

- Mark a sore spot under the body map. It shows on the map until you tap Better.
- Answering "Something hurt?" after a movement marks that spot too.
- When today loads a sore spot, the day offers to work around it.
- Hurt in Adjust today can add a replacement for each move left out. Neck is an area now.

## 0.484.2

- Fixes the 0.484.1 build.

## 0.484.1

- Cardio's page adds Since best, Sessions and Last, like a lift's page.
- Conditioning's page ends with your recent sessions, and the Core page with your recent core days.

## 0.484.0

- Cardio has its own card: this week's minutes and each activity. Tap it for pace, distance per week and your best.
- Conditioning has its own card: this month's sessions and time. Tap it for repeated workouts and new bests.
- In the Endurance pop-up, tap Cardio or Conditioning to open its charts.

## 0.483.1

- The Core page shows its chart first, then the tiles, like a lift's page.

## 0.483.0

- Core is one card: your core progress, its line, the plank test, core days this week and moves improving.
- Tap it for the Core page: the progress line with plank tests, and your moves grouped by what they work.
- Tapping a muscle or the heart shows this week: exact sets or minutes, then a row per movement or kind.

## 0.482.0

- Every ready-made warm-up move has an ⓘ with how to do it, the hockey warm-up included.
- The body map stays put when you switch to the heat map.
- Core is one card: the plank test first, then your most recent core movements.
- Good mornings and back extensions are listed as Lower back, beside the deadlifts.
- A past core rotation day shows the workout you did that day.
- Workouts done outside the plan show just their name; tap for what was in them.
- The day strip stops on whole days.
- Weekly training: dates under the bars, and Strength, Conditioning, Cardio and Sport in their own colours.
- Lift rows give long names more room.

## 0.481.0

- New Weekly training chart: each week split into lifting, conditioning, cardio and sport, with your planned days marked. Tap a week to see its days.
- Core shows each movement by hold time or reps, not weight. Tap one for its page.
- Deadlifts, RDLs, good mornings and back extensions all sit under Deadlift on the body map.
- Long exercise names wrap to a second line instead of being cut off.
- The sport warm-up says Hockey warm-up, is a white card, and can be skipped or ticked done.

## 0.480.0

- Workouts: each lift is one row with a small trend line. Tap it for the lift's own page.
- A lift's page shows every session, light weeks shaded, sick or changed days marked, your record circled and your next planned set.
- New estimated max on each lift's page.
- Weekly training now sits right under Workout days.
- The Routines button no longer shows cut-off lines.

## 0.479.0

- Custom repeats open on their own screen instead of a pop-up.

## 0.478.0

- Repeating tasks keep their due date: it's the first due date, and repeats count from it.
- Repeats: Daily, Weekly, Monthly, Yearly, or Custom for every 90 days and the like.
- Every 90 days now saves as 90 (it was cut to 52).

## 0.477.0

- + Conditioning is now + Additional: add conditioning, or a mobility or stretching routine or an isometric workout, to just that day.
- What you add is optional: it never counts against finishing the day. ✕ takes it off.

## 0.476.0

- Changed a program and then ended it? Next time you pick it, start from your version or the default.

## 0.475.0

- Back from a movement never logs what you typed; it's kept for when you come back. Log still logs it.
- Warm-up ticks stay when you close and reopen the warm-up.
- A late workout stays on today until every movement is logged or skipped.

## 0.474.0

- A new heat map: muscles warm up as you train them steadily and improve, cool off when missed, and only turn blue after about a month away or a real loss of strength. Tap a muscle to see why.
- A heart beside the body shows endurance, from hockey, rowing, running, rucking and conditioning.

## 0.473.0

- Stretching: add it to a day like Mobility, one routine or a rotation, including goalie hips and splits.
- Long movement names fit in the top bar; Swap is now its icon.
- A day without a program workout is titled by its own workout.

## 0.472.0

- On a hockey day, the warm-up can be for your workout (as planned) or for hockey; switch it inside the warm-up. A hockey warm-up is there to open whenever the planned one isn't for hockey.

## 0.471.0

- Isometric days: a rotation of timed holds like Core, on any day. Pick Isometric when adding a workout.
- A monthly test on the first isometric day: max wall sit, dead hang and push-up hold, on one card.

## 0.470.0

- The date at the top of the day stays on one line.
- The warm-up card is back to its name and routine; tap it to see the moves.

## 0.469.0

- Mobility: add it to a day like a Warm-up, as one routine or a weekly rotation. Ready-made routines or your own; tap ⓘ on a move for how to do it.

## 0.468.0

- Go light is now Adjust today: Low energy, Short on time, Sick, or Hurt. Short on time fits a warm-up and your picks into 15, 30 or 45 minutes.
- The warm-up card lists every move, Shoulder prep included.

## 0.467.0

- After Yes on a game, How hard? is back; the check mark saves it and clears the card, with no Done step.

## 0.466.0

- The week strip snaps to whole days.
- Yes on "Did you do…?" saves straight away; tap the game under Additional on the day to set how hard it was, or how long you stayed when its time varies.
- Go light has an Any option for time. Match the day shows what each warm-up holds, and the warm-up rotation looks like the core rotation.

## 0.465.0

- A warm-up can be one routine, match the day's lifts, or rotate through a list you pick.
- New warm-ups for each kind of day, and Shoulder prep on any day with weights.

## 0.464.0

- Go light: on a low-energy, sore, busy or sick day, answer a few questions and get a lighter version of today. It counts as done, and you can undo it.

## 0.463.0

- The week strip scrolls a day or many at a time; the arrows still jump a week, and a reset button brings you back to today.

## 0.462.0

- The week strip pages smoothly: the card no longer grows when Today shows, and opening a coming day keeps its dates.
- Diagnostics leaves out the network pauses Android makes while the app is in the background.

## 0.461.0

- Look ahead (and back) in the week: page the days with the arrows or a swipe, and open a coming day to see what's planned.
- Arms days: a rotation of arms workouts like Core days. Pick which are in it, or make your own.
- Rest days say Rest day.

## 0.460.0

- Rest days say Rest day! on the Workouts card, whether the plan has them or you pressed Rest / skip.
- A rest day shows as a grey dot in the week, and a skipped day's workouts fade so nothing looks open.

## 0.459.0

- The offline bar clears itself as soon as Kairos answers, or when you come back to the app.
- Diagnostics keeps more history, folds repeats into one line, records when the network goes and comes back, and uses a smaller font.

## 0.458.0

- Home cards are all at least as tall as the Workouts card, so they line up.

## 0.457.0

- Hockey is now Ice time, with a skate icon.

## 0.456.0

- A rest day in your plan just says Rest day: no Rest / skip and no + Conditioning. Anything you do log that day still shows.

## 0.455.0

- A past day you already logged no longer says "logging late" when you open a movement or a core workout.

## 0.454.0

- The workout plan shows "Saved" after each change, with a Done button at the bottom.

## 0.453.0

- The monthly plank test is its own card on the day, apart from the core workout.
- In the workout plan, Core reads like Warm-up: tap the workout's name to change the rotation.
- The plank test numbers look like the other record tiles.

## 0.452.1

- The plank test shows under Core even when Core has weighted charts too.

## 0.452.0

- Core's chart is now the plank test: your best and latest time with PFT points, and every test over time.

## 0.451.0

- Fixes the home-screen widget showing "Can't show content" on a busy week.

## 0.450.0

- When the home-screen widget can't draw, Settings → Diagnostics now says why.

## 0.449.0

- Times show and type as minutes and seconds (2:06), and the set boxes are narrower.
- On a core day, the timer for a side plank has Switch: it keeps each side's time, pauses 1–3 seconds, and fills every set.

## 0.448.0

- Adding a public skate to the calendar doesn't file it as hockey.

## 0.447.0

- Core day screen: each movement under its own heading, with Skip, Timer and Log once at the bottom and one "how did it feel" for the workout. The timer fills the next hold.
- Carries (suitcase, farmer, overhead) log weight and distance in yards.

## 0.446.0

- A core day is one card on the day page. It opens every movement on one screen, each in its own section, with one Log.
- Weights is now called Strength.

## 0.445.0

- Progress opens on today's muscle group, or the next one planned, instead of yesterday's. Core shows its hard sets and bests.
- Adding a warm-up lets you pick the routine right there, or make a new one.

## 0.444.1

- Fixes the 0.444.0 build.

## 0.444.0

- Core days: add Weights → Core to a day and pick core workouts for its rotation. Each week brings the next one, with its sets filled in; a missed week repeats it.
- Eight ready-made core workouts, with equipment or without, and you can make your own.
- On the first core day of the month, a max plank comes first, scored on the Marine Corps PFT.
- Timed holds now show target times to beat.

## 0.443.0

- Workout days shows core days (and other days without weights) in their own colour; the legend sits in two tidy rows.
- Planks and other holds count on the heat map. A plank's best shows its Marine Corps PFT points.

## 0.442.0

- The body map has a heat view: tap the flame to see how many hard sets each muscle gets a week, over 1 week to all time. Tap a muscle for its heavy sets and best lifts.

## 0.441.0

- Progress shows everything you've lifted, whatever your plan is now: muscles you no longer program (like Arms) stay on the body map, in Workout days and in your records.

## 0.440.0

- Timer number choices show each font and colour as it looks; the colours are neon.
- The floating timer window is black behind the numbers.

## 0.439.0

- Sets you haven't done yet stay on a lift after you leave it, so you can come back and finish.
- Log asks first when sets are left: Keep going or Finish for now.
- Fixes the 0.438 build.

## 0.438.0

- A running timer keeps going when you leave the app: a notification with the countdown (a status-bar chip on Android 16), and a small floating window with just the time.
- Choose what a timer does when you leave the app, and its number font and colour (Settings → Appearance).

## 0.437.0

- The warm-up card's check fills in when it's done; tap the card to open the routine.
- The warm-up timer asks which side to start on.
- Bodyweight movements like push-ups ask for reps only (with web 0.629).

## 0.436.0

- Button outlines are thinner.
- The Cardio card is one row, the height of the other cards.
- The home Workouts card is as tall as the others and lists what else is on the day: conditioning, cardio, or a game.

## 0.435.0

- Recent workouts shows one entry per day, like "5/3/1 · Legs"; deleting one removes that day's workouts.
- A day with nothing planned no longer says "logging late".
- Warm-up timer pauses: 0, 1, 2, 3, 5 or 10 seconds.
- Buttons on the workout screens share one style.

## 0.434.0

- ⓘ beside exercises in program setup, the plan editor and Log an additional workout.
- At the end of a cycle: Next cycle, with changes opens the setup on your plan as it is.
- Save, share or export is a proper button.
- "Server unavailable" clears by itself once the server answers again.

## 0.433.0

- Rest / skip day, + Conditioning and Log an additional workout are proper buttons.
- + Conditioning sits where Conditioning is in your section order.
- The day's title is your program's name (with the week under it), or the kind of workout.
- Past days name a game by its type, like "Hockey game · Back".
- Timed warm-up steps have a Timer: a full-screen countdown with the exercise name, what's next, both sides, and a pause you choose between.
- Warm-up cards are white.

## 0.432.0

- Program setup offers companion exercises of the right kind, never your main lifts, plus ones from the library you can add. Days are listed in weekday order.
- Warm-ups has its own place on the Workouts page: look through, edit and create them.
- Rest / skip is on the day you're logging.
- Rotation is with the programs; save, share, export and import are one button at the foot of the plan.

## 0.431.0

- A lift's sets are grouped: Warm-up, Main sets, then 5 × 10 or 5 × 5.
- Past days show what you logged, even when your plan has changed since, and only say "logging late" when nothing was logged.
- Opening Workouts no longer leaves "waiting to sync" behind, and anything waiting sends as soon as the app is opened.

## 0.430.0

- Warm-ups can be a routine: steps with reps, or timed holds with a Start button. Tap the warm-up on the day to follow it, or just check it off.
- Pick a ready-made warm-up or write your own in the plan editor, and switch it from the day.
- Choose the warm-up when starting a program.
- The workout timer can be dark, light or match the app (Settings → Appearance).

## 0.429.0

- 5/3/1 programs start each main lift with three warm-up sets (W), before the working sets.
- Program setup names each companion lift by type and shows Time for timed movements like planks; the setup screen is white.
- Program setup asks for your max, filled in from your best, with the training max under it.
- The Workouts page shows today's muscle groups first, and each movement's numbers are named.
- Cardio's title keeps to one line.
- Adding a workout to the plan opens a full screen.

## 0.428.0

- New programs: 5/3/1, Boring But Big, 5/3/1 for Beginners and Wave loading. Strength waves is now 5/3/1.
- 5/3/1 top sets are + sets: do as many good reps as you can.
- Starting a program goes step by step: days (two on one day is fine), lifts, warm-up, cardio and conditioning, then training maxes.
- Companion lifts can be swapped, removed or added, each with its own sets.
- My plans: save your plan and open it again later. Starting a program saves the plan it replaces.
- At the end of a cycle, choose how much each lift goes up, repeat, or switch program.

## 0.427.0

- Deadlifts have their own group, Deadlift, on the plan, the charts and the body map.
- On a 5/3/1 day each set shows its percentage, and the plates button shows what to load.
- Timed movements like planks log by time in programs, with a timer on the movement.
- Add a conditioning workout to any day.
- Change program is on the Workouts program card.
- Program setup fills in your top weights.
- The Workout days chart shows every day you've logged.

## 0.426.1

- How did it feel is now a slider: slide to Easy, Solid, Hard or Too hard and tap the check to save it. The small bandage is for when something hurt.
- Cardio is one card: Concept2 and add are on it, and rows from Concept2 can't be deleted.

## 0.426.0

- Export your workout plan and your own workouts to a file, with everything you've logged if you like, and import a file to replace your plan or add to it.
- Share your plan with the household. A parent approves it, then anyone can start from it under Household plans.

## 0.425.0

- Plan Conditioning as "Pick on the day", then pick one, build one from the equipment you have, or write your own that day.
- Pick one lists the household's workouts with your last result and the household best, filtered by length, format and the equipment you have.
- Workouts can have a Scaled version. Younger people start on Scaled, and results show which one was done.
- Once you have a month of conditioning, you're offered a monthly benchmark to track your progress.

## 0.424.1

- Starting the timer on a workout you already logged today asks first, since the new result replaces it.
- Add cardio opens in its own sheet.
- The workout plan's choices (category, muscle group, sets, copy from) open the same full-screen list as the calendar.

## 0.424.0

- New: a timer for conditioning workouts. Tap Start on the workout; it counts you in, beeps over music, buzzes and keeps the screen on.
- AMRAPs count rounds with +1 round, EMOMs and Tabatas call each interval, and for-time workouts stop with Done.
- Each conditioning workout shows your last result and the household best, and asks how it felt.
- EMOM workouts can be built with their length in minutes.

## 0.423.1

- Cardio shows as a card with Add cardio and Skip on it.

## 0.423.0

- New in the plan: Cardio (any row, run, ruck or jump rope fills it, Concept2 included) and Warm-up (done with a tap).
- Set the order of your workout day once for every day, or differently for one day.
- Pick how a lift is done in your plan: 3 × 5, 5 × 5, 3 × 8–12 or a 5/3/1 wave.
- Say how cardio and games felt: Easy, Solid, Hard or Too hard.

## 0.422.0

- Connect Concept2 under Settings → Concept2 and your rows show up in the day's Cardio on their own.
- A Concept2 row replaces rowing you entered by hand that day, with Undo.

## 0.421.0

- Tap ⓘ beside a movement to see how it's done, with a link to watch it. It's on the set logger, Swap, and when adding movements to a plan.

## 0.420.0

- Workouts suggest things now: the next weight, a lighter day, a swap around something that hurt. Nothing changes unless you say so.
- A set much heavier than your recent best gets a quick check.
- Start a workout program from the home page.

## 0.419.0

- New: workout programs, under Programs on the Workouts page. Pick one, choose your days and lifts, and it writes your plan.
- Logging sets shows the program's target for each set, and marks the top set.
- Light and test days show as open circles on the charts.

## 0.418.0

- Logging sets shows your best weight for 1, 3, 5 and 10 reps, and marks a new best.
- Say how a lift felt, or that something hurt.
- Charts can show one rep range at a time, and a tapped point shows its reps.
- New: weekly training, with weeks trained in a row.

## 0.417.0

- Logging sets: the movement's name is back at the top, with Swap beside it.
- Remaining sets −5 / +5 now changes the grey weights in the sets you haven't entered.

## 0.416.0

- The app uses the same fonts as the website.
- Logging sets is tidier: "lb" and "×" sit beside the boxes, Swap is next to the name, and the buttons along the bottom are no longer cut off.

## 0.415.0

- Log workout has a new look: the day, what you're training and how far through you are, then each section with a card per movement.
- Logging sets has a new look, with Skip, Calculator and Log along the bottom.
- Planks and other holds log time when added to a plan.

## 0.414.0

- Strength workouts log every set. Tap a movement to log its sets; last time's show as hints.
- The week strip shows the last 8 days. Tap a day to log it.
- The page is titled by what you're training.

## 0.413.1

- The paper plates picture is no longer cut off at the bottom.

## 0.413.0

- Change your password in Settings.

## 0.412.0

- The menu hides Hockey until it's set up, and Money when there's nothing in it.

## 0.411.0

- Characters grow from every day, not just perfect ones.
- Today's growth shows straight away, in a lighter colour.
- The bar's colours show what you did to grow your character.
- This month shows your days of work toward the family goal.
- New: How scoring works, in Settings.

## 0.410.0

- Hockey sections collapse and expand. They start collapsed and stay how you leave them.
- Arrange puts the Hockey sections in your own order.

## 0.409.0

- New Hockey section: the week's stick & puck, drop-in, parent & child and youth open hockey, with sign-up counts.
- Add a session to your calendar in one tap.

## 0.408.0

- 16 more shopping icons: naan, couscous, sandwich cookies, buttermilk, sprinkles, candy, party and foam cups, pens, gift cards and more.
- Men's and women's deodorant each have their own icon.

## 0.407.1

- Emoji shopping icons (apples, bread, anything you type in) get the same dark-mode tile.

## 0.407.0

- Shopping icons sit on a small light tile in dark mode, so they look clean on a dark page.
- Store icons no longer have a white card and border.
- Removed the feminine care icon.

## 0.406.0

- 49 new shopping icons: baking, fruit and herbs, more cuts of meat, muffins, bagels and more.

## 0.405.1

- The workout body map in light mode is a softer grey.

## 0.405.0

- Groceries is now called Shopping.
- Add an item, the startup screen, money banners and overdue workouts now follow dark mode.
- The workout body map is easier to see: a dark figure in light mode, a light one in dark mode.
- Fixed the paper plates icon in dark mode and the missing ground sausage icon.

## 0.404.1

- The widget's + button is grey like refresh, and both icons have lighter lines.

## 0.404.0

- The widget's + and refresh buttons are larger icons without circles.

## 0.403.0

- New event type: Anniversary, all day and every year like Birthday.
- Birthday and anniversary names are no longer suggested when naming an event.

## 0.402.0

- Today's date is no longer circled on the widget.
- A repeating event has one end: each one lasts its day, with just an end time for timed events.

## 0.401.1

- The Quiet widget style is now called Accent.

## 0.401.0

- The widget spells out the month again, in a lighter font.
- New Quiet widget style: a color bar beside each event and outlined tasks, with no names.
- Shorter labels in Appearance.

## 0.400.0

- Add your birthday in Profile.
- Tap the month or year in the date picker to jump straight to it.

## 0.399.0

- Fixed stray circles around dates on the widget; only today is circled.
- Events lasting several days show once, with the day they end.
- The date fits on a narrow widget.
- Task lines on the widget are slimmer than events.
- The widget can follow your phone's light or dark setting on its own.
- The widget list shows a sample week before you add it.

## 0.398.0

- New home-screen widget: your next 7 days of events and tasks.
- Tick tasks off from the widget; + adds a task or an event.
- Theme can follow your phone: System, Light or Dark.
- Choose the widget's event style and whether it shows the whole family under Appearance.

## 0.397.0

- Logging a different weights workout now has a reps box beside the weight.

## 0.396.0

- A workout day is complete only once every movement is logged or skipped.
- Skip now skips just that movement, and stays skipped when you come back.
- Reps stay filled in when you reopen a logged workout.
- The reps box says "reps".

## 0.395.0

- The character page updates right after you swap companions in the gallery.

## 0.394.0

- The home page tells you when it's your turn for a shared chore.

## 0.393.0

- One family-goal vote each month; voting for another idea moves it.
- The home card stops asking you to vote once you have.

## 0.392.0

- Use a companion as your profile picture: open it in the gallery and pick a stage.

## 0.391.0

- Opening an .ics invite now shows the new event instead of the home screen.
- Notification taps open the right screen when Kairos was already running.

## 0.390.0

- Kairos icon now shows full size in "Open with" and share menus.

## 0.389.0

- Open .ics calendar invites from email in Kairos to add them as events.
- Files with a whole schedule suggest subscribing instead.

## 0.388.0

- The event Notes row now behaves like every other row on the form: tap it and
  the note opens on its own screen with a Save, the same way the address and
  event name already do. The row itself shows one line of the note.
- Closing that screen without saving leaves the note as it was.
- A note shows only when you open an event for its details, directly under the
  address, with an icon so it reads as part of the event rather than a loose
  line. It never appears on the chips in the grid.
- Needs web 0.580.0 (unchanged — no server work in this one).

## 0.387.0

- Events and medical appointments take a short note — flight details, a
  confirmation code, what to bring. It sits under the address and above the
  notifications, and shows on the event when you open it.
- A parent can file an event under anyone else in the house: the Calendar row
  now offers My calendar, Family calendar, and each person, for a child's
  doctor appointment, hockey practice or school event.
- Picking someone as the owner takes them out of the event's "share with" list,
  since nobody needs an event shared with them that they already own.
- Needs web 0.580.0.

## 0.386.0

- Every movement on a Log workout card now has its own Rest / skip, Calculator
  and Log buttons, under a rule of its own. Two movements added to one plan
  together look exactly like two plans sharing a muscle group.
- Logging one movement leaves the others on the card alone, and only the button
  you pressed shows the spinner.
- The calculator sends its weight back to the movement whose button opened it,
  not to the first movement on the card.
- A movement already logged today says "edit weight" on reopening the page, not
  just after a save made in the same session.
- Needs web 0.579.0.

## 0.385.0

- One row of squares on the companion card: it fills with growth and breaks
  where each stage ends. No separate growth rail underneath, and no "growing"
  caption.
- Deepening keeps its own short bar.
- Needs web 0.578.0.

## 0.384.0

- A companion deepened before it was grown keeps its glow but must now be raised
  to adult before the next egg, and its bar shows the stage segments again.
- Deepening uses a shorter bar of its own instead of the full growth rail.
- The caption just says "A new egg is ready!".
- Needs web 0.577.0.

## 0.383.0

- Tap a companion in the gallery to make it your active one again. It resumes at
  the growth it had, and your current companion goes back to the gallery keeping
  everything it grew. Deepening then works as normal once it is fully grown.
- The dialog says what the swap costs before you tap, not after.
- Needs web 0.576.0.

## 0.382.0

- Fixes a companion that was deepened before it was grown being drawn as an
  adult. The sprite follows the growth actually done, never the glow.
- The skill-blend cells are back on the card; growth sits below them as one
  segment per stage, with a gap between, so the stages are visible at a glance.
- Needs web 0.575.0.

## 0.381.0

- Companion card now shows one bar: progress through whatever the companion is
  doing, with a tick where each stage begins. No more skill-blend cells plus a
  separate egg meter.
- Deepen is offered only on a fully grown companion, and starts a phase rather
  than switching the glow on instantly. The glow means it finished.
- The monthly hatch cap and its "Shiny"/"Ready next month" states are gone.
- Needs web 0.574.0.

## 0.380.0

- School work you are behind on is tinted on the row, not just shown with a red
  date. The tint clears once it is done.
- School rows now say "ahead of Oct 20" or "moved from Oct 8" next to the due
  date when the work has been pulled forward or pushed back. Needs web 0.573.0;
  an older server just doesn't send that part.

## 0.379.0

- Movement history labels start in one column and values end in another, rather
  than sitting against each other.
- "Recent" is now "Latest", matching the web. It had been shortened to fit, so
  the two platforms named the same line differently.

## 0.378.0

- The movement history moved to the right of the entry fields, in the column
  above the Log weight button, instead of sitting underneath them.
- Three fixed lines: Best (heaviest ever, weight only), Best reps (the most reps
  ever done, with the weight they were done at), Recent (the last session, even
  if lower than both). A line with nothing behind it shows a dash.
- No dates on the app, and the unit is not repeated — it is already beside the
  weight box on the same row.

## 0.377.0

- Recent workouts shows the weekday above the date (Mon over 10/5), both hard
  left, matching the web.
- Each movement on the Log workout card now shows Best, Best reps and Last,
  above the Log weight button.
- The REPS tile no longer reads "none logged yet" while LAST on the same card
  shows the lift at x2 — it falls back to the best rep count at any weight.
- Needs web 0.568.0 for the per-movement summary; an older server omits it and
  the card simply doesn't show that block.

## 0.376.0

- The weight and reps boxes are now three digits wide instead of stretching, and
  they line up with the buttons underneath: weight over Rest / skip, reps over
  Calculator. Reps no longer sits hard right.
- Seconds on a held movement uses the same box size, so a weight, a rep count and
  a seconds field are no longer three different widths on one screen.

## 0.375.0

- The family goal now shows on the home screen, and a parent can check it off
  there. The button only appears once every kid has finished their month.
- A goal picked in an earlier month that was never checked off now carries
  forward instead of disappearing, on the Family goal screen and on home. It is
  judged on its own month, so September's goal unlocks on September.
- Needs web 0.565.0 for the carried goal. Against an older server the field is
  simply absent and the card shows the current month as before.

## 0.374.0

- Logging an overdue workout from the phone now records the day you actually did
  it, so it counts for the day it was due but shows up on the day it was done —
  in Workout days, the progress charts and Recent workouts. Matches the web.

## 0.373.0

- Workout days now fits the screen, so the current week is always the last column.
  Sixteen fixed columns were wider than a phone, and the newest ones — including
  this week — were being drawn past the right edge.

## 0.372.0

- A day with three muscle groups splits into wedges, four into quadrants, five or
  more into bands — matching the web.

## 0.371.0

- Workout days reaches the current week. It was ending several days short, so this
  week never appeared.
- A day with three or more muscle groups splits into that many colours instead of
  showing only the first two.
- Swap now sits against the end of the exercise name rather than parked at a fixed
  column, where it hung over empty space beside short names.

## 0.370.0

- The button that clears a muscle selection is a reset icon rather than a calendar;
  it undoes a selection, it does not open a date.

## 0.369.0

- An opened "Additional charts" no longer runs straight into "Lift progress" — there
  is a gap at the foot of the chart and above the whole-plan cards.

## 0.368.0

- Workout days squares take the muscle group's colour, matching the body map, and a
  day with two muscle groups is split on the diagonal like the web.
- "Additional charts" is larger; the "Every session" label is gone and the charts
  have room between them instead of running together.

## 0.367.0

- Chart dots and rep bars take the muscle group's colour, matching the body map and
  the web.
- Section labels are muted instead of accent-coloured, so the screen is not all one
  colour, and "Additional charts" is now large enough to find.
- Removed the rep pills under the chart; they repeated the card above them.
- "Best weight at each rep count" is now "Best reps per weight".

## 0.366.0

- Both bodies stay on screen; a back-only lift leaves the front grey rather than
  removing it.
- "Show details" is now "Additional charts" and holds only that movement's chart.
- "Which lifts are moving" is now "Lift progress". It and Workout days cover every
  movement instead of only the muscle you have selected.

## 0.365.0

- Progress opens on a body. Tap a muscle to see just that group's lifts; the figure
  shades what the lift works, strongly for the muscle it trains and faintly for the
  ones it also uses. A multi-group day lights all of them, and the calendar button
  returns to today. Needs web 0.551.

## 0.364.0

- "Which lifts are moving" and "Workout days" now appear once at the bottom of
  Progress instead of repeating identically inside every movement's details.
- Each movement's details now hold only what is about that movement: its best
  weight at each rep count.

## 0.363.0

- A movement can sit in no muscle group: pick "No group" when adding it and it charts
  as its own progress block, named after itself. For lifts like the deadlift that are
  neither a back lift nor a leg lift. Needs web 0.548.

## 0.362.0

- Progress reads your logged history, so a rotation or no plan at all still shows your
  lifts. A weekly plan still leads with its planned movements. Needs web 0.547.

## 0.361.1

- Fixed a flaky sync test. No app behaviour changed; the test raced SyncManager's
  own startup replay for a single mock response.

## 0.361.0

- A held movement (a plank, a wall sit) is logged as minutes and seconds instead of a
  single number. The server stores seconds; this used to send whatever was typed, so the
  same plank logged here and on the web differed by sixtyfold. Needs web 0.546.1.
- A previously logged hold reloads into the right boxes rather than putting its seconds
  in the minutes field.

## 0.360.1

- Fixed the build: the new weekday DTO was called PlanDayDto, a name already taken
  by the plan editor's own type. It is PlanWeekdayDto now.

## 0.360.0

- Progress is one block per muscle group, stacked, each with its own numbers and plot.
  The movement dropdown is gone — it hid everything but one lift.
- Six equal tiles per movement, including reps at the record and your last session.
  Dates read "29 Sep".
- "Workout days" replaces "Did you show up": coloured by muscle group, a row only for
  weekdays your plan uses, Sunday first, month labels and bigger squares.
- The session plot draws points only, no connecting line.
- The rep-count card says why it is empty instead of disappearing.
- Removed the TODAY card; each progress block is headed by its muscle group instead.
  Needs web 0.545.

## 0.359.0

- The lift view leads with the numbers — record, 30-day change, time since your best
  and session count, each in its own tile — and the chart moved behind "Show details".
- Show details adds three cards, matching the web: best weight at each rep count,
  which lifts have moved in 90 days, and a 16-week grid of the days you logged a set,
  coloured by movement with a key.

## 0.358.0

- Swap sits just after the movement name in a fixed column, so it is in the same
  place on every card instead of pinned to the right edge.

## 0.357.0

- Overdue and today's cards are now the same card, differing only in background:
  same three buttons, same wording, same sizes.
- The weight box is one size everywhere and smaller, its hint reads "weight", and
  reps sit at the right edge.
- The swap list is in plain alphabetical order by muscle group, each group named in
  bold in the theme colour.
- The Home workouts row counts a muscle group once ("Core · Legs", not
  "Core · Core · Legs"). Needs web 0.541.

## 0.356.0

- Overdue cards: the entry fields get the full width and the Skip and Log buttons sit
  underneath. The reps field had squeezed the weight box until "today's max" wrapped
  onto three lines.
- Each movement is named once, with its Swap button on the same line, matching the web.
- A muscle group is named once per card instead of repeating on every workout under it.

## 0.355.0

- The swap list is grouped by muscle group with a heading for each, instead of one
  long alphabetical run. Your movement's own group comes first, then the rest.

## 0.354.1

- Fixed the build: the legacy single-plan payload still constructed `WorkoutBlockDto`
  positionally, so the new `muscleGroup` field swallowed the exercise list. All call
  sites for changed data classes now use named arguments.
- The lift view shows the session count, matching the web.

## 0.354.0
- Swap is a button now, not a word you had to know was tappable.
- Two workouts for the same muscle group share one card — "Chest" once at the top, each workout with its own fields and buttons underneath.
- A swapped movement sticks after you log it: the slot shows what you actually did instead of going blank on the next load. Needs web 0.538.
- The lift view now says how much the movement has moved in the last 30 days, how long since your best, and your last five sessions, above the rep-max row.
- "Log something else" is now "Log an additional workout", matching the web.
## 0.353.0
- Swap a planned movement for a variation, today only — tap Swap on the movement and pick front squat instead of back squat, incline instead of flat. Your weekly plan is untouched and next week comes back as planned. Anything you have already typed in stays.
## 0.352.0
- Logging a lift takes an optional rep count beside the weight. The record is still the weight — reps ride along so 185 × 5 and 185 × 12 stop looking identical. Leave it blank and nothing changes. Needs web 0.537.
- The progress chart now leads with the record for the movement you are looking at — heaviest set, the reps it was done for, and when — and shows the best weight you have actually lifted at each rep count underneath. Real logged sets only, no estimated maxes.
## 0.351.1
- The cross-fade from 0.351.0 now actually applies to back *gestures* — swiping back no longer shrinks the screen into the middle. (0.351.0 only changed the button-back path.)
## 0.351.0
- Back now closes the side menu instead of navigating the screen behind it.
- Screens cross-fade when you go back, instead of shrinking into the middle and vanishing. The fade still follows your finger during a back swipe.
## 0.350.1
- Fixes a crash on launch introduced in 0.350.0 by the remembered menu width.
## 0.350.0
- Swipe right from anywhere to open the menu, instead of reaching for the logo. The calendar keeps its swipes for changing day/week, so there the logo still opens it.
- Back now closes the menu instead of navigating behind it, and the menu traps focus properly for screen readers.
- The sidebar highlight follows where you actually are: coming back to Home with a back swipe no longer leaves the previous section lit up.
- Expanded/collapsed menu is remembered between launches.
## 0.349.0
- Skipping an overdue workout now actually clears it. The Skip button on an overdue card used to only grey out the movements on screen; the day stayed pending, so the late count and the card came back on the next load. It now rests that day on the server.
- Workouts screen shows an overdue count with a "Skip overdue" action that clears every late day at once. "Rest / skip" there still applies to today only, which is what it was always doing.
## 0.348.0
- Diagnostics: if the screen ever freezes again, the app now records whether the UI thread was actually stuck — and if it was, what it was stuck on — into Settings → Diagnostics. A crash on any thread is recorded there too. Nothing else changes; this only adds lines to the existing trail.
## 0.347.0
- A shiny companion now looks shiny: gold glow behind it, gilded sprite, name in gold — and it keeps a gold frame and star in the gallery for good.
- Making your companion shiny no longer uses up one of the month's three hatches — it costs the egg only, and is now offered once those three are gone. The button is hidden when your companion is already shiny. Needs web 0.534.
## 0.346.0
- Internal: regression test for queued changes sending themselves when Kairos comes back, with no manual trigger. Pairs with web 0.532.

## 0.345.0
- The page cached for tomorrow now carries that day's schedule, chore badges and reading progress, so a morning with Kairos down shows a real page rather than a bare one. Needs web 0.531.
- Internal: the just-after-midnight refresh no longer re-schedules (and so cancel) itself while running.
## 0.344.0
- Tomorrow's Home page is cached alongside today's, and a refresh runs just after midnight, so the new day is already on the phone if Kairos is unreachable when you wake up.
- If the app was left open across midnight and the server can't be reached, Home now switches to the cached new day instead of leaving yesterday on screen.
## 0.343.0
- Changes made while Kairos was unreachable now send themselves as soon as the server is back, even if the phone's connection never changed. Previously they could sit as "waiting to sync" until the network flapped or the app was reopened.
## 0.342.0
- Home now asks for the phone's date explicitly and keeps one cached page per day, so a cached dashboard can never be shown as a different day. If today's page was never loaded, Home says so instead of painting yesterday.
- Today's Home page is refreshed in the background while Kairos is reachable (and again after midnight), so an outage later in the day finds today's data already on the phone.
- Writes are queued only when the request demonstrably never reached the server; a dropped connection mid-request still reports a failure rather than risking a duplicate.

## 0.341.0
- When the server is down but the phone has a network, taps are now saved and sent when it's back, instead of failing with an error. Previously only a phone with no signal queued changes.
- Home says when it is showing an earlier day's page because the server couldn't be reached, rather than letting yesterday pass for today.
- Answering a "Did you go?" prompt while the server is unreachable now sticks instead of reappearing on the next load.
## 0.340.0
- Fixes 13 grocery icons that carried the icon sheet's white card and caption behind the picture (sunscreen, sponges, plastic cutlery, paper plates, pain reliever, lotion, hand soap, light bulbs, batteries, allergy medicine, air freshener, first aid, dryer sheets). Pairs with web 0.530.
## 0.339.0
- Groceries: tap Edit and each item gets a small box for a quantity (1-99). Leave it blank for none; otherwise the line reads "Distilled water × 10" once you tap Done — on the list, in the cart and on the web. Needs web 0.529.
## 0.338.0
- Add an item now lists every item Kairos has a custom icon for (244), not just what the household has bought before — pick it with the right spelling instead of typing it. Items already in your catalog show once, as before.
- Reading: a book on the bookshelf opens the same book page as one you're reading; delete now lives only on that page (the small bin on each shelf row is gone).
## 0.337.0
- Adds 30 more grocery icons (chocolate chips, coffee filters, k-cups, plums, pomegranate, cannoli, doritos, sunflower seeds, almonds/cashews/walnuts/pistachios, beef & turkey jerky, protein bar, granola, cornmeal, heavy cream, whipped cream can & tub, sliced cheese, black olives, distilled water, motor/avocado oil, car oil & air filters, birthday candles, iceberg lettuce, backpacking food). Pairs with web 0.527.
## 0.336.0
- Reading: tap a book to open its own page — title, author, size, progress and reading goals, laid out to read rather than edit. Edit and delete moved there (pencil and bin, top right); the card itself keeps the page box, Save, Shelve and Mark finished.
## 0.335.0
- Calendar: switching the All-day toggle now tidies the dates/times — no invalid 00:00–00:00 timed event, and a midnight-boundary end no longer adds a day when converting to all-day.
## 0.334.0
- Calendar: a legacy cached all-day event (restored offline before the first refresh) no longer shows the next day as its end.
## 0.333.0
- Calendar: all-day events show inclusive dates (a one-day event reads the same start and end); editing the end date no longer moves the start; Save is blocked while the end is before the start.
## 0.332.0
- Calendar: the editor loads the event's true start and end, so an overnight event (e.g. 10 PM → 1 AM) opens as the whole event instead of a single day's slice; Save is disabled on an invalid interval.
## 0.331.0
- Calendar: an event ending at midnight now edits as 12:00 AM the next day instead of 11:59 PM; the offending time turns red when the end is before the start.
## 0.330.0
- Store icons render as pictures (not raw token text) in the “Which store?” picker.
## 0.329.0
- Groceries: bottled-water icon updated to a clean transparent version.
## 0.328.0
- Groceries: removed the white box around the bottled-water icon.
## 0.327.0
- Groceries: added 12 juice & drink icons (orange/apple/grape/cranberry juice, lemonade, sweet & iced tea, kombucha, hot chocolate, chocolate milk, apple cider, coconut water).
## 0.326.0
- Groceries: retired the old monochrome (MDI) icons and removed their drawables.
## 0.325.0
- Groceries: fixed the 12 store icons (removed baked-in names) and added 29 drink & seafood icons.
## 0.324.0
- Groceries: fixed six prepared-meal icons that had a word baked into the picture.
## 0.323.0
- Groceries: store icons render as pictures across the groceries screen.
## 0.322.0
- Groceries: added 185 colorful custom grocery icons plus the renderer for them.
## 0.321.0
- Groceries: pull-to-refresh on the groceries screen.
## 0.320.0
- Workouts: rotation controls relabeled (Add a rotation / Stop rotation); the weekly “Active now” button restyled white with accent text.
## 0.319.0
- Workouts: pause/resume toggle for the weekly plan.
## 0.318.0
- Workouts: “Starts on” date control for the weekly plan.
## 0.317.0
- Workouts: the rotation screen uses a white background.
## 0.316.0
- Workouts: “Cycle starts on” date picker for rotations.
## 0.315.0
- Groceries: colorful MDI grocery icons (superseded by the custom icon set in 0.322+).
## 0.314.0
- Fixes a crash when editing a calendar event and tapping the end time. Events whose end time worked out to midnight or later (for example a late-evening event, or one where the end wasn't after the start) pushed the time picker past 24:00 and crashed it. The picker now clamps to a valid time, and an end time can no longer be held or saved past 23:59. Cumulative (0.305-0.314).
## 0.313.0
- Brings calendar events into the offline-sync identity system that reading, groceries, money, tasks, and school already use. A calendar event created offline now carries a durable client id, so on reconnect it's de-duplicated server-side (a retried create whose response was lost no longer makes a second event) and it correlates through the same temp-id remapping as everything else — editing or deleting an offline-created event before reconnecting now resolves to the real event. Pairs with server 0.497. Cumulative (0.305-0.313).
## 0.312.0
- Fixes a real gap in the 0.311 offline-sync work: when an item created offline finally syncs, its temporary id is now rewritten to the server's real id *in the saved queue itself*, not just in memory for that one sync attempt. Before this, if the connection dropped between the create landing and a follow-up change (move/edit/complete) replaying, that follow-up could be sent under the old temporary id, rejected, and lost. The fix now survives a dropped connection, an app restart, or a reboot. Also wires the offline-queue unit tests into CI so this can't silently regress. App-only; cumulative (0.305-0.312).
## 0.311.0
- Final offline-sync hardening. Adding something offline and then changing, moving, completing, or deleting it before you reconnect now works correctly. Each created item carries a durable client id, so the queued create and the follow-up actions that reference it are properly linked: when the create finally syncs and the server assigns a real id, the queued follow-ups are rewritten to that id before they replay, and an add-then-delete done entirely offline cancels out to nothing. That same client id also gives an offline-created item one stable id across an app restart (previously it could be rebuilt under a different id). No visible change when you're online — this only affects the offline-then-reconnect path. Includes deterministic tests for the queue logic. Cumulative (0.305-0.311).
## 0.310.0
- Completes the offline temp-id fix from 0.309, now that the server returns the id of anything you create. Adding a book, grocery, money entry, task, or school assignment while online swaps the temporary id for the real one the moment the server confirms — before the follow-up refresh — so any next action (edit, delete, move) always targets the id the server knows. If that refresh then fails, the item stays on screen and is saved to the on-device cache with its real id. Against an older server that doesn't return ids yet, an unconfirmed new item is dropped from screen and cache until the next successful load brings it back with its real id, so it can never be acted on in a broken state. School also gains the keep-on-refresh-failure behavior the other screens got in 0.306. Also hardens offline delete: deleting a just-created item with nothing queued to cancel now surfaces as an offline failure to retry, instead of silently succeeding. Cumulative (0.305-0.310). Pairs with server 0.495.0.
## 0.309.0
- Fixes the temp-id stranding edge: when you create something online and the follow-up refresh fails, the unconfirmed new item (which still has a temporary id) is no longer written to the on-device cache. It's already saved on the server and reappears with its real id on the next successful load, so a later action can never reference an id the server never had. Includes everything from 0.305-0.308 (cumulative).
## 0.308.0
- Cumulative release: re-includes every source change from 0.305-0.307 (a run of partial uploads had left the live branch a mix of versions). Also fixes CLIENT_BUILD, the number the app reports to the server for the minimum-version check, which had been left at 342 while the app was on build 360 — a stale value could make a current app look out-of-date to the server. No behavior change beyond that.
## 0.307.0
- Belt-and-suspenders on offline creates: the code that re-applies your queued offline changes now skips anything already present, so a create can never be added twice regardless of how the cache is restored. Internal robustness only; no visible change.
## 0.306.0
- Closes the last offline-durability edge: on screens that show a change immediately (Reading, Groceries, Bible, Money, Tasks), if the change reaches the server but the follow-up refresh fails (e.g. connectivity drops right after), the app now keeps your change on screen and saves it to the on-device cache, instead of reverting it and later showing the old value after a cold start. A failed change (server never accepted it) still reverts as before.
## 0.305.0
- Calendar: fixed a bug where an event created offline could appear twice after a full close (the cache stored the calendar with the pending change already applied, then applied it again on restore). The calendar now caches the plain server data and overlays pending changes once. Workout Log: logging or expiring a workout now updates the saved copy too, so a completed workout can't revert to un-logged after a cold start with the server down.
## 0.304.0
- The on-device cache now stays current after you change something. Previously a screen saved its data to the cache only on load, so a change made online (completing a task, logging reading, hatching a companion, etc.) updated the screen but not the saved copy — after a full close with the server down, the older state could briefly reappear. Now every successful change writes through to the cache, so what you last saw is what comes back offline.
## 0.303.0
- Reading Goals now shows your goal list offline (cached on-device, like Browse Workouts), instead of an error when the server's unreachable. Editing a goal's progress still needs a connection. Also fixed a consistency bug where pulling to refresh Workouts updated the on-screen Progress/This Week but not the saved copy, so a cold start could briefly show older numbers.
## 0.302.0
- Closes the last cold-start read gaps: the Workouts screen's Progress and This Week panels now paint from the on-device cache offline (like today's plan already did), and Browse Workouts keeps showing the last-loaded catalog when the server's down (sharing/deleting still need a connection). Also, the Reading Goals reminder no longer shows "Off" when offline — its value is now stored on the device and shown even without a connection.
## 0.301.0
- The main Workout screen now caches like the others (instant paint on cold start, offline-resilient). Offline edits are now overlaid on the cached data during cold-start recovery on every screen, so a change made offline no longer briefly disappears after a restart. Also: the cache scope now uses the full server origin, calendar day/week/month views cache in separate buckets so heavy browsing can't evict them, and CI now runs the database test.
## 0.300.0
- Extends the on-device cache to Character, Gallery, the Family goal (co-op), Games, and Workout history: these now paint their last-loaded data instantly (including after a full close) and survive a server outage, matching the other screens. (Correction: an earlier note said the cache already covered every screen — these were missed. The main Workout screen is still to come.)
## 0.299.0
- The calendar offline note now reads "You are offline - this day is not synced yet", and it clears itself the moment you're back online — it re-fetches the day you're on instead of leaving the note stuck over the calendar until you restart the app.
## 0.298.0
- Extends the 0.297 calendar offline behavior to the Day and 3-day views: opening a day you've never opened while offline now shows a short offline note instead of an endless spinner, matching agenda/week/month. Days you've opened before still show from the on-device database.
## 0.297.0
- Calendar offline behavior: a day, week, or month you've opened before now shows from the on-device database when the server is unreachable, instead of a spinner. For a period you've never opened while offline, the agenda/week/month views now show a short "you're offline — this view isn't saved" note instead of spinning forever. (Nothing preloads in the background; it saves what you actually open.)
## 0.296.0
- Money now also paints instantly from the on-device database after a full close, then refreshes, and keeps showing your last data if the server is unreachable. Its cache is keyed to the specific person whose money you're viewing, so switching between people can never briefly show the wrong person's figures. This completes the offline-first coverage across every screen.
## 0.295.0
- Reading, School, Chores, Groceries, Tasks and the Bible plan now paint your last-loaded data instantly — including after a full close — instead of a spinner, reading from the on-device database and refreshing in the background. If the server is unreachable they keep showing your last data instead of an error. These are single/list views, so nothing about what they show or how they navigate changes; they just appear faster and survive a server outage.
## 0.294.0
- Home now paints your last dashboard instantly — including after a full close — instead of a spinner while it loads, reading from the on-device database, then refreshing in the background. Home is a single view, so nothing about what it shows or how it navigates changes; it just appears faster. If the server is unreachable it keeps showing your last dashboard (as it already did).
## 0.293.0
- Calendar always opens on today again after a full close (0.292 had it reopening to the last view/date you'd had open). Returning to the calendar mid-session still restores where you were, as before. The instant-paint/offline-resilience from 0.292 stays — a cold start now seeds today's view specifically, so there's no spinner when today was already loaded, and it never opens on the wrong day.
## 0.292.0
- Calendar now paints instantly from your last-seen data even after the app was fully closed and reopened (a cold start), reading from the on-device database added in 0.291 — no spinner while it refreshes in the background. If the server is unreachable when you open the calendar, it keeps showing your saved calendar instead of an error. Note: after a full close, the calendar reopens to the view/date you last had (same as returning to it mid-session), rather than jumping to today.
## 0.291.0
- Internal groundwork for offline-first (no user-facing change yet): added a local database that will let screens open instantly from their last-loaded data even after the app is fully closed and reopened. Nothing uses it yet — this build just lays the foundation, starting with the calendar next.
## 0.290.0
- Added regression tests for the 0.289 offline-fallback crash fix: "server 502 with a cached copy → serves the cached copy" and "server 502 with nothing cached → returns the error cleanly, no crash." Made the offline interceptor testable. No behavior change from 0.289.
## 0.289.0
- Fixed a crash where the app would close immediately if the server was mid-reboot or running a migration (returning 502/503/504). The offline handler tried to fall back to cached data without closing the server's error response first, which threw an uncaught error and killed the app. Now it reads the error, serves your last cached copy if there is one, and otherwise shows the server error — the app stays open no matter what the server is doing.
## 0.288.0
- School: the catch-up pace note ("Do N a day for the next M school days to finish on time") is back on the home school detail for behind subjects. It existed only on the separate School screen; the home detail view (the one shown when you open a student) had a second progress renderer that was missing the note.
- School: subject dots now use each subject's consistent color (matching the admin year calendar) instead of grey — driven by web 0.484.
## 0.287.0
- Companions: monthly egg limit raised to 3 (was 2). When your egg is full but you've used up this month's hatches, the character now tells you the next egg can be hatched next month, instead of a full bar with no button. Needs web 0.482.
## 0.286.0
- Log workout: the plate calculator's "Use this weight" now loads the calculated weight into the today's-max field of the exact card it was opened from (works with multiple cards). Opening the calculator navigates away and back, which had been wiping the app's record of which card asked for it before the weight returned.
## 0.285.0
- Add/Edit book is now a normal full-screen page like the task and workout forms, instead of a pop-up dialog. This removes the black bar at the bottom for good — the form had been a separate dialog window that didn't inherit the app's edge-to-edge setup, which no other form uses. All the window workarounds are gone with it.
## 0.284.0
- Edit-book screen: removed the dark line along the bottom — the nav-bar contrast scrim is turned off, so the form is white to the very edge.
- Add-reading-goal: after picking a date, focus moves onto the visible "pick a date" row (and the date picker no longer auto-focuses its own text field), so the cursor doesn't land back in the page field and the keyboard stays closed — same as when the dialog first opens.
## 0.282.0
- Edit-book screen: stronger fix for the grey bands — the dialog now forces itself full-screen and drops the dim, so it's white top to bottom.
- Add-reading-goal: stronger fix for the keyboard reopening after you pick a date.
## 0.281.0
- Edit-book screen now fills the screen white edge to edge — no more grey band above and below the form.
- Adding a reading goal: after picking a date, focus no longer jumps back into the page field and reopens the keyboard. The dialog just stays open with the date filled in.
## 0.280.0
- Reading goals now show on the home page: a "Book reading" section under Bible reading lists each book with active goals and a progress bar toward the current goal's page (red when you're behind — past a goal's date without reaching it). Tapping it opens your books to log progress. This replaces the reading button that had been on the character screen. Needs web 0.479-0.481.
## 0.279.0
- Reading: the add/edit book screen is now a proper full-screen page (it had been rendering under the Reading header), the Save button is a filled theme-colour pill, and after picking a reading-goal date the keyboard no longer pops back open. Removed the explanatory blurb under "Reading goals (optional)." On the reading list, a bookmark icon in the theme colour now marks any book that has reading goals set.
## 0.278.0
- Log workout screen: on overdue cards the Skip/Log buttons now sit at the bottom, aligned with the entry field; the workout name (e.g. "Chest") is the larger bold heading with the exercise (e.g. "bench press") as a smaller subtitle, matching today's cards; and on single-exercise cards the exercise name above the "today's max" field is gone (it's already in the header). Settings > Default reminders now has a Reading goals row to set how far ahead the next reading goal appears (off, days, weeks, or a month). Needs web 0.478.
## 0.277.0
- Home now has a single Workouts card (like Chores and School) instead of a row per workout: it lists today's workout name(s) two per line with a "\u00b7" between them, shows "N overdue" in red on its own line, and reads "Complete for today!" in green when everything's done. The overdue count uses the scheduled-workout rule (a lift you skipped still counts even if you logged a sport that day), and tapping the card opens the full log page. Needs web 0.477.
## 0.276.0
- Overdue workout cards now use small icon tile buttons for Skip and Log (matching the full cards, just smaller) instead of pill buttons. Also backfilled this changelog: the update screen's "What's new" reads the top entry of CHANGELOG.md, and releases 0.271-0.275 had shipped without their entries, so it was stuck on an old note.
## 0.275.0
- Workout logging: overdue workouts now show above today's plan with a plural-aware "Overdue workout(s)" heading, and each overdue card is compact — the calculator is dropped and small Skip/Log buttons sit beside the entry field. Removed the redundant "today's max" label above the weight field (the placeholder inside already says it), and darkened the progress-bar track and empty XP squares so they're easier to read.
## 0.274.0
- Reading goals. Adding or editing a book is now a fullscreen page with an optional reading-goals section — set a page to reach by a date, added one line at a time. A Reading button appears on the character screen when you have live goals; it opens a screen where you type the page you're on to update the book and tick a goal done, with the current goal per book plus any inside its reminder lead. Needs web 0.467.
## 0.272.0
- The family-goal (co-op) screen now matches the web's monthly model: "This month," "X of Y finished their month," a smooth family progress bar, and each child's clean-days / target — instead of the old tier/floor language. Needs web 0.465.
## 0.271.0
- Character screen: companions now grow through stages and show a "Next egg" meter that glows in the rarity colour your current streak is unlocking (slate, then blue, purple, gold). The progress-bar track and the empty XP squares are darker and easier to read, and "Season" now reads "This month." Needs web 0.466+.
## 0.270.0
- Money screen: the search button now has a white background, and the person tabs at the top are white pill buttons (with an accent border on the selected one) so they stand out against the grey page.
## 0.269.0
- Game time list now shows a divider line between each person, matching the event editor and Default reminders screens.
## 0.268.0
- UI polish: the Default reminders screen now uses the white, divider-separated layout from the event editor instead of the plain grey list. The Software update screen background is white to match. On the Profile screen, the Change photo and Adjust framing buttons are now white with theme-coloured text. And the Log workout date chip uses a plain calendar icon (the previous one had the date-range underline, which didn't fit a single-day picker).
## 0.267.0
- Completed the Android 17 migration: targetSdk is now 37. The one Android 17 behavior change that affects Kairos is Local Network Protection — an app targeting API 37 needs a runtime permission to reach a server on the local network. Kairos now declares ACCESS_LOCAL_NETWORK and requests it only when the configured server address is local (a private IP, or a .local/.home/.lan/.internal hostname), both at first setup and on launch for a returning device; once granted, it reconnects automatically. Internet-facing servers are unaffected and never see a prompt. Known gap for a later pass: a normal hostname that resolves to a LAN address via split DNS isn't auto-detected yet (that needs the reactive connection-failure path).
## 0.266.0
- Completed moving all icons onto the app's own KairosIcons set. The last few Material icons (back arrow, close, check, add, refresh, the chevrons, calendar) are now drawn in the same stroked style as the rest of the app, and the material-icons-core dependency has been removed entirely. Every icon in the app now comes from one consistent, self-contained set — no more deprecated icon library, and no visual mismatch between the stroked glyphs and the old solid Material ones.
## 0.265.0
- Added a stroked back-arrow to the KairosIcons set and switched it in on two screens — Settings > Profile and Settings > Diagnostics — as a preview of moving the remaining Material icons into the app's own icon system. Every other back arrow is still the Material one for now, so the two can be compared side by side.
- Fixed a calendar-icon inconsistency: the Workout Log's date icon now uses the same KairosIcons calendar glyph as the rest of the app (it was the odd one out on the Material icon).
## 0.264.0
- Build-system migration, stage 2 (libraries): Navigation Compose 2.9.8 to 2.10.1 and Compose BOM 2025.08.00 to 2026.09.00 (Jetpack Compose 1.12), on compileSdk 37. This completes the modernization started in 0.263.0 — the app is now on the current AGP 9 toolchain and current-stable Compose/Navigation. Compose 1.12 no longer bundles the Material icons library, so it is now declared explicitly (material-icons-core, pinned at its final 1.7.8 release). No intended behavior changes; the drawer, Chores, Calendar, offline mode and navigation should all work exactly as before.
## 0.263.0
- Build-system migration, stage 1 (toolchain): Android Gradle Plugin 8.13.2 to 9.4.0, Gradle 8.13 to 9.6.0, and the move to AGP 9's built-in Kotlin (dropped the org.jetbrains.kotlin.android plugin; the Compose and serialization compiler plugins stay). compileSdk stays 36 for now. No app behavior changes — same features, newer build system. compileSdk 37, Navigation 2.10 and Compose 1.12 come together in stage 2.
## 0.262.0
- Brought the menu's background blur back, the safe way: the blur is now attached only while the drawer is open or animating, so the extra graphics layer it needs exists for that brief moment and is released once the drawer is closed. Previously the blur was attached permanently (a persistent layer even with nothing to blur), which was the leading suspect for the intermittent white screen. Same visual effect, without the always-on layer.
## 0.261.0
- Updated the UI toolkit toward current while staying on the AGP 8 toolchain: Navigation Compose 2.9.0 to 2.9.8 (includes NavHost/predictive-back fixes) and Compose BOM 2025.06.01 to 2025.08.00 (Compose 1.9). Navigation 2.10 / Compose 1.12 were intentionally skipped — they require Android Gradle Plugin 9.1+ and compileSdk 37, which is a separate toolchain migration.
## 0.260.0
- Diagnostic for the intermittent white screen: removed the app-wide background blur that wrapped the whole navigation host. Modifier.blur() keeps all content in a separate graphics layer even when the menu is closed, which is the leading suspect for the frozen-white-window symptom (navigation and data kept working underneath). The menu still dims the background with its scrim; only the blur is gone. Added drawer open/closed breadcrumbs so a future occurrence shows whether it lines up with the menu animation.
## 0.259.0
- When the phone has internet but the Kairos server is down (a 502/503/504 from the proxy while the container restarts or a deploy is mid-flight), the app now falls back to the last cached data instead of showing a full-screen "Request failed" error — the same way it already handles airplane mode. A slim bottom banner reads "Kairos server unavailable — showing saved data" and clears once the server answers again. If a screen was never loaded while online, it still shows the real error since there's nothing cached.
## 0.258.0
- Up-for-grabs chores now respect who they're available for (set per chore in the admin web). The Chores-page roster lists everyone a chore is available for — people who've never done it show "never", and anything past 90 days shows "+90d ago". On the home chores card, a shared chore only appears for people it's available for, says "You've never done this" when you haven't, and shows a red "!" badge by the name when you're the one who's gone longest without doing it. Needs web 0.452.
## 0.257.0
- Home: the up-for-grabs "last done" line now reads "You last did this Xd ago" — your own most recent completion of that shared chore, matching the Chores-page table. (The wrong day count came from the server; needs web 0.451.)
## 0.256.0
- Chores page: the "Up for grabs" heading is now in your theme color, and an open chore shows a green "up for grabs now" pill (paused shows a grey pill). Each up-for-grabs and always-open chore now shows its badge to the right of the name. The Always-open section is now grouped by chore — the chore name (with badge) above a per-person tally for the week — and it's counted from real completions now, so it actually appears (a chore done this week shows up; the section clears each week). Pull down to refresh the Chores page.
- Home: up-for-grabs chore cards now show "Last done Xd ago" (any person), flagged amber once it's past twice the chore's interval. Needs web 0.450.
## 0.255.0
- Chores page: the shared-chore section is now "Up for grabs" and, on parent/admin phones, moves up to sit right under "This week" and above the weekly rotation. The name+number chips are gone; instead each up-for-grabs chore shows everyone who has done it with how many times (last 90 days) and when they last did it, sorted most-recent first so whoever's overdue to pitch in sinks to the bottom (a stale "last done" is flagged amber). Always-open chores become a simple per-person tally for the current week that clears itself each week. Needs web 0.449. Cumulative; load 0.255.
## 0.254.0
- Log workout card: reordered the action buttons to Rest / skip, Calculator, Log weight. Calculator's icon and label now use the theme color. Log weight is now a filled button in the theme color with a white icon and label while it's the primary action, and slowly fades to a greyed-out button with theme-color icon and label once the block is logged (or while it's saving it stays filled). Rest / skip is unchanged.
## 0.253.0
- Game time: pull down to refresh, matching the home and calendar screens. Works on the household list and the per-person detail view.
## 0.252.0
- School: a completed assignment now shows a green check in front of it in the student's Today list, so you can see what's done versus still due even when they're not at 100%. The student card shows "Complete for today!" only when everything due today is actually finished (it counts only what's still left, not the day's total), and both the card and the detail hold off on "Complete for today!" while an after-class "did you attend" check-in is still open.
## 0.251.0
- 3-day view: fixed the day names/dates drifting off-center from their columns (a side effect of the 0.250 header fix) — the header row is now pinned to the left so each date sits centered over its day again, while the incoming day still keeps its full width.
## 0.250.0
- 3-day view: fixed the day name rendering vertically (one letter per line) as a new day slid in from the right — the incoming column now keeps full width and the label slides in normally. Also locked the scroll axis on the first movement so a vertical swipe scrolls the hours and can’t be flipped into changing days by slight sideways movement; only a clearly sideways swipe pages days now.
## 0.249.0
- Changing an event's start time now preserves its length (the end shifts with the start) instead of resetting to the event type's default duration. Added a Refresh button to the calendar top bar (next to Today) so you can reload without scrolling up to pull-to-refresh.
## 0.248.0
- The event name now opens a full-screen search (like the address field) instead of the inline dropdown: tap the title to search remembered names or type a new one. Type-anything still works and is remembered on save. Replaces the messy inline drop.
## 0.247.0
- Editing an event: changing the start date now carries the end with it (preserving the event's length), so moving the start to an earlier day no longer turns a short event into a multi-day one. Changing the end to before the start now carries the start back too, instead of doing nothing.
## 0.246.0
- Editing a repeating event now offers "This and future events" (in the Edit-repeating-event dialog) alongside "This event" and "All events." Events before the one you edit stay unchanged; this one and all later ones get the change. Needs web 0.433. Cumulative; load 0.246.
## 0.245.0
- New-event name field now suggests names you've used before: as you type the event title, matching remembered names appear below (alphabetical) — tap to fill. Type anything new and it saves and is remembered for next time. The list is managed on the web (Admin -> Event names). Needs web 0.432. Cumulative; load 0.245.
## 0.244.0
- Removing a workout from a plan (Edit plan) now asks to confirm first, so a stray tap on the trash icon can't drop a workout silently. Cumulative; load 0.244.
## 0.243.0
- White-screen diagnostics, round 2: added a persisted UI breadcrumb trail (last 30 nav destinations, dialog open/close, and session changes) under Settings -> Diagnostics, with a Copy button. It survives closing/reopening the app, so a user who hits a white screen can reopen and read/send exactly what led up to it - no logcat needed. Instrumented the two dialogs in the implicated area (schedule detail, school extra-work). Type-of-screen only, never user data. Cumulative; load 0.243.
## 0.242.0
- White-screen investigation (two users on old build 273/0.221): added durable navigation diagnostics - every destination change logs the route and full back stack under logcat tag "KairosNav", so a future report names the exact blank destination and shows whether Home is really behind a Home-detail screen. Hardened the Home Chores/School detail screens: removed the LocalViewModelStoreOwner !! (latent NPE) and added a recoverable fallback so those screens can never render a blank surface. Instrumentation + hardening; root cause not yet proven from the OS-only log. Cumulative; load 0.242.
## 0.241.0
- Maps the server's new split auth codes (needs web 0.430): missing_bearer -> recoverable (never drops enrollment); invalid_token / device_revoked / device_expired -> a dead token (-> DeviceInvalid, which keeps the token). Unrecognised/older unauthenticated still handled as before. Cumulative; load 0.241.
## 0.240.0
- Extended enrollment-loss protection (the "strong #5"): a rejected device token is no longer destroyed automatically. Instead the app enters a new DeviceInvalid state that KEEPS the token, so a later successful validation silently restores the session with no user action. A friendly "Reconnect this phone" screen (naming who it was set up for) offers recover / re-enroll / forget. The token is only ever cleared by a deliberate action - re-enroll (replaces it), change server, or the new "Forget this device" button. Converts all three automatic clear paths (boot validate, api /me-confirmed, refreshMe). Cumulative; load 0.240.
## 0.239.0
- Two more structural guards against false de-enrollment (cumulative with 0.236-0.238): (1) runAuthed now refuses to send any authenticated request when no credential is loaded, so no future caller can recreate the tokenless-401 bug; (2) before ever clearing enrollment on a 401, the app now re-confirms with a deliberate /me check using the loaded token - a spurious endpoint 401 can no longer strand a valid phone; only a second positive "unauthenticated" clears the token. Load 0.239; supersedes 0.236/0.237/0.238.
## 0.238.0
- Notification worker now retries if it fires during session bootstrap (cold start) instead of silently skipping the refresh, so reminders stay current. Rounds out the re-enrollment race fix. Supersedes 0.236/0.237 (cumulative).
## 0.237.0
- Root-cause fix for the recurring forced re-enrollment (cold-start race). Three layers: (1) a 401 whose request carried NO Authorization header is treated as a missing-credential race, never a dead token, so it can't wipe enrollment; (2) bootstrap now loads the stored token BEFORE building the authenticated service, closing the window where a background call could fire tokenless; (3) the background notification poll no longer clears the session on a 401. Supersedes 0.236.
## 0.236.0
- Fix recurring forced re-enrollment: the background notification refresh (which runs at boot) no longer de-enrolls the phone when its /notifications/upcoming call returns a 401. Only interactive calls clear the session now, so a transient or boot-time 401 on the background poll can't wipe enrollment.
## 0.235.0
- Log workout page: overdue workouts (past days never logged) now appear at the top under an "Overdue" heading with a light-red card tint, each logging to its own day; then "Today's plan". (Pairs with web 0.426.)
## 0.234.0
- Home workout row: dropped the empty circle and "tap to log"; it now reads the workout name with "Log" on the right (like Chores' "Open"), and shows a green "Complete for today!" once the day's workout is done.
- Log workout page: removed the redundant per-movement "Skip" text (the card's Rest / skip button covers it).
## 0.233.0
- Removed the now-dead workout action-sheet code (the old "Log workout / Rest day" pop-up and its view-model plumbing).
## 0.232.0
- Tapping a workout on the home screen now goes straight to the Log workout page — the "Log workout / Rest day" pop-up is gone. (Stage 4 of the workout redesign; pair with web 0.422 so the home row lists all of the day's blocks.)
## 0.231.0
- Weight calculator: the total now sits on the left with a themed "Use this weight" button on the right. Opening the calculator from a log-workout card's Calculator tile and tapping Use this weight drops the total into that card's weight field and returns you to the log page (other cards stay blank; you still tap Log weight). The button only appears when the calculator is opened from a card. (Stage 3 of the workout redesign.)
## 0.230.0
- Log workout cards now have three tiles instead of one button: Log weight, Rest / skip (that exercise only), and Calculator. After logging, the tile eases to grey and reads "logged", then settles on "edit weight"; Rest / skip greys to "skipped" and taps back to reset. (Stage 2 of the workout redesign; the calculator hand-off and home entry point are next.)
## 0.229.0
- Log workout page: removed the "Expire this workout" button, and the date and "Log something else" buttons now sit on white instead of blending into the background. (First step of the workout-logging redesign.)
## 0.228.0
- Home screen category order now matches the web: Bible reading, Chores, School, then Workouts.
## 0.227.0
- School progress: the "falling behind" / "getting ahead" tag now sits next to the class name (not out on the right) with a tinted pill background, matching the web.
## 0.226.0
- Chore badges: a chore that carries a glyph (grass or water, set in the web Chores admin) now shows that icon after its home summary line on the day it's done — once for a one-time chore, ×N for an always-open one done several times. Matches the web card.
## 0.225.0
- Up for grabs is now one tap: the button on a pool chore claims it for you AND marks it done in a single request — no separate claim-then-complete step — matching the web. Added grass and water chore-badge icons ahead of the completed-today badges.
## 0.224.0
- Chores full screen: removed the Release button (release stays on the web); Always open and Up for grabs now live in the Chores card, ordered Overdue → Today → Always open → Up for grabs → Get ahead, with matching filled buttons. Fixed the get-ahead flame icon (clearer, aligned).
- Home Chores card: no longer miscounts always-open/up-for-grabs as "to get ahead"; adds a small line for up-for-grabs (the chore name if one, else "Up for grabs chores are available"). "Complete for today!" only shows when you have personally-assigned chores.
## 0.223.0
- Chores full screen now matches the web (same as School): white background, bordered white cards with divider lines, filled checkbox rows (subject-first, strikethrough when done) with a Release button on pending chores, a Get ahead section with a flame + bonus and a theme-colored "Do it now" button per chore, and Always open in a card. (Requires web 0.410 for Release.)
## 0.222.0
- School "Do some extra work": tapping a subject now opens a pop-up with its next lesson and an "Add to today" / "Subjects" choice, matching the web. "Add to today" pulls the lesson into today and reschedules (server-side); the pop-up advances to the next lesson or closes. (Requires web 0.409.)
## 0.221.0
- Build fix for 0.220: import SchoolCardProgressDto in the home screen (the School full-screen Progress rows referenced it without an import). No behavior change.
## 0.220.0
- Home School full screen now matches the web: white background, School-year end date, checkbox rows in bordered cards with divider lines (subject-first), a Progress section (finish dates, ahead/behind), a "Do some extra work" section with subject buttons, and an add-assignment action. (Requires web 0.408 for the progress/get-ahead data.) Chores full screen gets the white background; its detailed styling is next.
## 0.219.0
- Build fix for 0.218: thread the new home nav callbacks through DashboardContent and add the missing scroll imports (the full-screen School/Chores work from 0.218 is unchanged).
## 0.218.0
- Home screen: School work and Chores are now cards that open a real full screen (with a top bar + back arrow), like adding a calendar event or task — because they're interactive. Completing work there updates the home behind it. The School tab's per-child view stays an informational pop-up, matching the pattern: interactive = full screen, informational = pop-up.
## 0.217.0
- School and Chores now open as a full screen (top bar with icon + title + back arrow, scrollable body) like the add-event / create-task screens — not a pop-up. Tap a School child card, or the home Chores card, to open it; back returns.
## 0.216.0
- School and Chores now open in a proper pop-up window (a modal overlay) instead of expanding in place. The window matches the web overlays: a rounded card with an icon + title header, a close button, and scrollable Overdue / Today / Progress / Get ahead / Always open sections, with "Complete for today!" in green. Tap any School child card, or the home Chores card, to open it.
## 0.215.0
- Fixed a home-screen crash ("Unexpected JSON token … getAhead[0].bonus") for users whose next get-ahead chore had a fractional bonus (e.g. 0.5). The chore-bonus field is now read as a decimal instead of a whole number.
## 0.214.0
- Restored the "Add school work" (+) button on the School tab. The tab stays view-only for ticking work off — the + just adds an assignment/test.
## 0.213.0
- School tab is now view-only — it shows what's due, done today, and overdue for each child, with no way to tick work off (work is completed on each person's own home screen; scheduling stays on the web).
- The home Chores card now includes Always open chores in its list (Overdue / Today / Get ahead / Always open), and the separate home "Always open" section is gone. The Chores page is back to its normal layout.
## 0.212.0
- Home: Chores now have their own tidy card that expands to the pop-up layout — Overdue, Today, and get-ahead chores — with "Complete for today!" in green once nothing's pending, keeping the home screen uncluttered like School.
- Chores page: the "Always open" list now rolls up (collapsed) so the page stays tidy; tap to show it.
## 0.211.0
- School is now personal-first: a child sees their own work laid out like the web overlay — Overdue, Today, per-class Progress (projected finish + ahead/behind + catch-up), and get-ahead — with "Complete for today!" in green when the day is done. Parents see each child summarized on a card (their own on top if they have work); tap a card to expand the same overlay. Scheduling/admin stays on the web.
## 0.210.0
- Home screen: overdue ("carried over") work now sits under its own category — oldest first, above that day's items — instead of one lumped list. Each grouping header now shows its side-menu icon and brand color.
## 0.209.0
- Instant return extended to Chores, Tasks, Groceries, Reading, School and Bible: each shows its last data immediately and refreshes in the background, instead of a spinner. (Tasks and School also no longer spin when they already have data.) Money is unchanged for now.

## 0.208.0
- Switching calendar views (agenda/day/week/3-day/month) no longer spins each time \u2014 a view you've already opened stays cached and shows instantly, refreshing in the background. (Caches still clear after an edit so nothing goes stale.)

## 0.207.0
- Calendar return is now fully instant: the visible page (not just the frame) is seeded from the snapshot, so the brief page spinner is gone too.

## 0.206.0
- Returning to the Calendar now shows its last view instantly (kept in memory across navigation) and refreshes in the background, instead of a spinner. Navigation itself is unchanged.

## 0.205.0
- Fixed navigation being stuck on the first-visited page (the 0.204 state-preservation change was incompatible with the shared section route). Cache fallback and the refresh line are unchanged.

## 0.204.0
- Navigation is instant: returning to a section shows its last data immediately instead of a spinner (its state is preserved).
- Screens fall back to cached data when the server is unreachable, even if the phone reports it's online.
- A thin progress line at the top shows when data is refreshing in the background.

## 0.203.0
- Sport attendance prompts now stick around until answered \u2014 a practice nobody confirmed keeps its Yes/No prompt (with the day shown) instead of disappearing after that day.

## 0.202.0
- Log workout now shows every planned workout for the day (e.g. Core and Arms), each with its own Log button.
- Skip a single exercise (do part of a workout, skip the rest) with a per-movement Skip toggle.
- Expire a missed workout to close it so it stops showing as due.

## 0.201.0
- Added a sorbet icon for grocery items like Island Way Sorbet.

## 0.200.0
- The Game time detail view now has a white background and the gamerscore “G” badge is properly centered.
- Swiping back (or the back button) now closes an open calendar event, add/edit sheet, or game detail — returning to the previous screen instead of jumping to Home.
- (Also includes “Recover this phone” self-service re-enrollment from the previous build.)

## 0.199.0
- Added “Recover this phone” to the setup screen: enter your username and password, get a one-time code emailed to you, and set the phone back up yourself — no admin or home PC needed.

## 0.198.0
- Added diagnostics for the occasional “set up this phone” re-enrollment issue: the setup screen now shows the exact reason the phone was signed out (e.g. a server auth rejection vs. a token that couldn’t be decrypted), so the cause can finally be identified instead of guessed at.

## 0.197.0
- Fixed the blue “update available” dot being slightly clipped on your profile picture in the collapsed side menu.

## 0.196.0
- Game time on the phone now shows a small Xbox or Steam icon by each person, matching the web — based on which system they actually play on.

## 0.195.0
- Game time on the phone now matches the web: parents can tap any person’s card to open a detailed view with their stats, a Sunday–Saturday bar chart of the week, and their games. A child sees their own detailed view as the main screen. Gamerscore shows as a green “G” badge and the wallet balance with a wallet icon.

## 0.194.0
- Fixed event pictures (birthdays, holidays, and other events) not appearing on the event details screen after an app update. They load reliably now, and events without a picture still show no banner.
- The “Save … for next time” address popup now shows both a Friendly name and the Full address, so it’s clear exactly what’s being saved. For non-admins, saved addresses go to an admin for approval.

## 0.193.0
- You now get a notification (and the dot on the app icon) when an app update is available, so you can update from your own phone — no need to ask anyone for a code. Tapping it opens the update screen.
- Tap your profile photo to open Settings (the separate gear button is gone). The update dot now shows on your profile.

## 0.192.0
- Fixed the app sometimes showing “Set up this phone” and asking for an invitation code even though the phone was still enrolled. A brief network or gateway hiccup could make the app wrongly conclude it had been signed out; it now keeps your enrollment through those. Logging out only locks the phone — it never removes it.

## 0.191.0
- New Game time screen: each person’s time played today, this week, and this month, their top games, and their Xbox gamerscore / Game Pass / Microsoft balance.

## 0.190.0
- Calendar events with a background picture now show it on the event details screen; events without one show the plain header (no empty grey banner).
- Fixed the edit and delete buttons touching on the event details screen.
- Fixed the small "update available" dot on the menu logo being clipped at the top.

## 0.167.0
- Closing a calendar event you're adding or editing (via X or Back) now asks
  "Discard changes?" if there are unsaved changes, so you can't lose them by
  accident.

## 0.166.0
- Reworked the event location field. Tapping "Where" now opens a full-screen
  address search: the box sits at the top and matching saved addresses fill the
  space above the keyboard as a scrollable list, so results can never hide
  behind the keyboard (replacing the drop-up). Also set the activity to
  adjustResize so the keyboard insets are delivered correctly under edge-to-edge.

## 0.165.0
- Restored the app-wide "tap outside a field to close the keyboard" behaviour
  (its files never actually reached the deployed build in 0.157.0).
- The event location suggestions now open ABOVE the field instead of below it,
  so the keyboard can't cover them — the earlier scroll-into-view approach
  wasn't reliable against the edge-to-edge keyboard.

## 0.164.0
- When you open an event's location in maps, a matched place flagged "open by
  name" now sends its name plus address to the nav app (a better pin in Google
  Maps / Here WeGo); homes still navigate to the address alone. Saving a new
  address from an event has a matching toggle (on by default).

## 0.163.0
- Event cards now show a saved place's friendly name above its address (e.g.
  "Iceplex" over the street address) when the event's location matches your
  address book — the address stays for navigation.

## 0.162.0
- Actually fixed address suggestions hiding behind the keyboard. The form is
  drawn edge-to-edge, so the scroll area now reserves the keyboard's space
  (imePadding was applied in the wrong order before) — suggestions scroll fully
  into view above the keyboard.

## 0.161.0
- Simplified the address book to a flat, searchable list — addresses are just a
  name and address now, no categories. Every address is offered on every event.

## 0.160.0
- Fixed address suggestions being hidden behind the keyboard on the event "Where"
  field — they now scroll into view above it as you type.
- Removed "Birthday" from the address categories.

## 0.159.0
- Renamed the "Appointment" event type to "Event" everywhere it shows (the type
  picker, the calendar filter, reminder defaults, the address category). The
  underlying type is unchanged, so existing events are unaffected.

## 0.158.0
- The event "Where" field is now a saved-address picker: tap to browse the
  address book, type to filter by name or address, tap to fill in the full
  address. A brand-new address offers "Save for next time" — a parent/admin's
  saves straight away, anyone else's is sent for admin approval — with a
  duplicate check.

## 0.157.0
- The soft keyboard now closes on any tap outside a text field across the whole
  app (previously only the task creation screen), via one top-level handler.

## 0.156.0
- "Show complete" moved out of the top bar into the task list as a caret toggle whose words state
  the action: "Show complete" (caret right) flips to "Hide complete" (caret down).
- Parents/admins get a "Show only mine / Show everyone" toggle to hide other people's tasks.

## 0.155.0
- Edit tasks: a pencil icon in the Tasks top bar toggles edit mode; tapping a task opens it in the
  assign screen pre-filled, where you can change anything (including converting to/from recurring)
  and Save, or Delete (deleting a recurring task removes the whole series). Parents/admins can edit
  any task; others only their own. A recurring task edits as one series, not the generated copies.

## 0.154.0
- Completing a task from its alert now auto-refreshes an open Home/Tasks screen, so the checkbox
  ticks itself a moment later instead of needing a manual refresh.
- The keyboard now closes when you touch anything outside the task name field (a toggle, picker,
  etc.), not just empty space.
- Advanced sub-text now reads "Due date, recurrence, and reminders".

## 0.153.0
- Fixed the task alert "Complete" action not completing the task: completion now runs through a
  background worker that waits for a network and retries, instead of a fragile in-receiver call.
- Updated the recurring-task notice wording.
- Tapping outside the task name field now clears focus and closes the keyboard.

## 0.152.0
- Task alerts now have Open and Complete actions. Open takes you to the home dashboard where the
  task lives; Complete checks it off in the background and dismisses the alert (recurring tasks
  return on their next date). Tapping the alert opens the dashboard too.

## 0.151.0
- Task alerts: under Advanced, "Remind me" adds a notification time (a clock that follows your Time
  format setting). One-off tasks alert on the due date; recurring tasks alert at that time on each
  occurrence. Alerts fire through the same scheduler as calendar reminders, respect the Task alerts
  toggle, and tapping one opens Tasks.

## 0.150.0
- Turning on Repeat for a task now clears the due date — a repeating task schedules itself, and its
  end comes from how long it repeats — with a one-time note explaining why.

## 0.149.0
- Settings -> Appearance: "24-hour time" is now "Time format" — tap it to pick System time, 13:00,
  or 1 PM from a pop-up, with the current choice shown beneath the label. "System time" follows the
  device's own clock setting.

## 0.148.0
- Settings -> Notifications: "Reminders" is now "Calendar reminders", and there's a new "Task
  alerts" toggle alongside it. Turning either on prompts for notification permission if needed.

## 0.147.0
- Assigning a task now has an "Advanced" toggle that reveals the due date and a "Repeat" option.
  Turn on Repeat to make it recurring — frequency (daily/weekly/monthly), interval, weekdays, and
  an end (never / after N times / until a date) — the same options as web admin.

## 0.146.0
- Assigning a task now defaults to you (the parent/admin) at the top of the "For" list, instead of
  whichever person the server happened to list first.
- Recurring tasks show a repeat icon before their name in the task list.

## 0.145.0
- Removed the retired username/password + enrollment-code setup screens, now replaced by the
  invitation-code and lock-screen flow.
- The join screen's "confirm your password" step (adding a phone) now has a "Forgot your
  password?" link that emails a reset code, so a forgotten password isn't a dead end there.

## 0.144.0
- Logging out now locks the phone instead of un-enrolling it: the phone stays yours, and you get
  back in with your username and password — no new code needed. A brand-new phone (or one a
  parent revokes in Household admin) still needs an invitation code.
- Setting up a blank phone is a single "enter your invitation code" screen (create a password,
  confirm to add a phone, or set a new one for a reset). The old separate sign-in + child-device
  code setup is gone.

## 0.143.0
- "Have an invitation code?" on the sign-in screen now takes the new short invitation code (or a
  link): enter it to create your password (new account), confirm it (add a phone), or set a new one
  (reset), and the phone enrolls in one step.

## 0.142.0
- Forgot your password? The sign-in screen now has a "Forgot your password?" option: enter your
  name or email and, if an address is on file, a single-use reset link is emailed to you. Opening
  it in the app lets you set a new password and enrolls the phone.

## 0.141.0
- New-account onboarding in the app: tapping an invite (a "kairos://join" link), or pasting it
  via "Have an invite link?", opens a screen to create your password (new account) or confirm it
  (returning to add a phone), and enrolls the device in one step. No browser, no Authelia.

## 0.140.0
- Turn off your own reminder for an event: open it, tap Edit, and switch off "Remind me about
  this". It affects only your reminder (and the whole series for a repeating event) — everyone
  else’s stays on.

## 0.139.0
- Groundwork for per-person event reminders: a new event's reminders now go to just you
  (a personal event) or everyone (a family event). Choosing individual recipients on the
  web is coming next.

## 0.138.0
- The "Other" event type is now "Medical / Dental", and these events are red by default.

## 0.137.0
- Tapping an event now shows its type and the reminders currently set on it, before you edit.

## 0.136.0
- New calendar events now start with a default reminder based on their type: Appointment
  and Class 30 minutes before, Work shift 15 minutes, Birthday and Other none. Existing
  events are never changed.
- New Settings → Default reminders screen to set the default reminder for each event type.

## 0.135.0
- Event locations are now tappable: open an event's details and tap its location to launch it
  in your maps app, ready to navigate.
- Reminder notifications for events that have a location now include a "Navigate" action that
  opens the spot in your maps app. Tapping the notification itself still opens the calendar.

## 0.134.0
- Tapping a calendar reminder notification now opens Kairos straight to the calendar.
- New events no longer default to a time that's already passed: the start time rounds up to
  the next 15 minutes (e.g. at 10:10 it defaults to 10:15) instead of the top of the hour.

## 0.133.0
- Fixed calendar reminders not firing: creating or editing an event now reschedules its
  reminder alarms immediately, instead of only after the next app launch or the background
  refresh. (Previously an online event change didn't trigger a reschedule at all.)

## 0.132.0
- Text fields (event titles, names, notes, and the like) now auto-capitalize the first
  letter as you type. Numeric, email, password and address fields are unaffected.
- Calendar time picker now matches your clock setting: it shows 24-hour when military
  time is on, instead of always AM/PM.

## 0.131.0
- Software update: fixed the install-permission step. After you allow Kairos to install
  apps and return, the screen now re-checks the setting and continues straight to the
  download, instead of getting stuck on the "Allow installs" prompt. That prompt now only
  appears when the permission isn't granted yet.

## 0.130.0
- Software update screen: the installed version number now uses your theme color.

## 0.129.0
- In-app updates (part 2): the Software update screen can now download and install an
  update directly. Tap "Download & install", allow Kairos to install apps once, and the
  system installer takes over. No browser involved; updates install in place.
- Software update screen: the installed version now shows as plain text (no boxed field
  that looked editable), in the theme's text color, with the build date next to it.

## 0.128.0
- The "update available" badge dot is now light blue.

## 0.127.0
- In-app updates (part 1): Kairos now checks GitHub for a newer release on launch
  (and in the background), with no browser involved. When one is available, a green
  dot appears on the settings gear and an "Update available" row shows in the menu.
- New Settings → Software update screen: shows your installed version, what's new in
  the available version, and a "Check for updates" button. (One-tap install lands next.)

## 0.126.0
- Offline queue hardening (from a security review):
  - A queued offline write now stores a server-relative path and is always replayed
    against the server you're currently signed into — it can never be sent to a stale
    or different host.
  - Your device token is only ever attached to requests going to your configured
    server (API, sync, and avatar image loading), never to any other origin.
  - The queue is cleared automatically on sign-out, re-enrollment, a server change, or
    an expired login, so one person's pending writes can never replay under another.
  - Replaying a write is smarter about failures: temporary problems (auth, timeout,
    rate-limit, server errors) are retried; only writes the server flatly rejects are
    dropped, and those are now logged/counted instead of vanishing silently.
  - The offline queue is capped so a long outage can't grow it without bound.

## 0.125.0
- Calendar: switching views (day, 3-day, week, month, agenda) now always returns to today,
  instead of keeping the date you had paged to.
- Event editor: "Share with" no longer lists the event's owner (you can't share with
  yourself), and uses the standard share icon.
- 24-hour clock now reads 01:00 / 13:00 / 23:00 (with minutes) on the calendar axis.
- Settings: Notifications description updated. Spelling: "colour" is now "color" (American).

## 0.124.0
- Offline handling for profile settings: changing your colour offline is queued and syncs
  when you reconnect (and the drawer ring updates then). Changing your photo needs a
  connection — it now says so instead of failing silently. Appearance and the notifications
  switch are on-device settings, so they already work offline.

## 0.123.0
- Reminders now fire. With reminders turned on, each event's reminder posts a notification
  (the event's name) at the right time — at start, or the minutes/hours/days/week before
  you chose. Recurring events remind on each occurrence; reminders re-schedule after a reboot
  and when you change an event.

## 0.122.1
- Notifications settings: a "Sound & vibration" link that opens Android's own settings
  for the reminder channel, where you control sound, vibration, pop-ups, and on/off.

## 0.121.0
- Event editor: add reminders to any event — tap "Add notification", pick a time (at
  start, 10/15/30 min, 1 hour, 1 day, 1 week, or a custom amount), and add more than one.
  Each shows a bell and how long before, with an X to remove. New events pre-fill the
  event type's default reminder.
- Settings: clearer section descriptions.

## 0.120.0
- Settings → Notifications: simplified to a single on/off switch (with a plain On / Off
  status) plus the test button. Reminder times will live on each event instead.

## 0.119.0
- Settings → Appearance: a 24-hour (military) time switch — the calendar's hour axis
  and times show as 13:00 instead of 1:00 PM.
- Notifications settings simplified: a master switch, which events (yours / all / family),
  and birthdays. Per-event reminder times now live on each event (coming to the event
  editor next), rather than a per-type list here.

## 0.118.0
- Settings → Notifications (first part): choose what you're reminded about — a master
  switch, which events (yours / all / family), birthdays, and each event type, each with
  its own lead time (at start, 15 min, 1 hour, or 1 day before). All off by default, and
  a "Send a test notification" button to check it works. Actually firing reminders at event
  times comes in the next update.

## 0.117.0
- Settings → Profile finished: change your photo and frame it (drag to move, pinch to
  zoom) right on the phone, and pick any custom colour — not just the eight presets —
  with your last custom colour remembered. Your photo, framing and colour sync to the web
  and everywhere they show.

## 0.116.0
- Settings → Profile: pick your colour — your avatar ring, your calendar events, and
  everywhere your colour shows, on the web too. (Changing your photo and how it's framed
  is coming next.)

## 0.115.0
- Settings → Appearance: dark mode, plus a colour theme for the whole app — teal
  (default), olive drab, green, blue, purple, pink, orange, or red. The accent,
  sidebar, buttons, highlights and backgrounds all follow your choice. Stored per
  device, so each tablet or phone can look how you like.

## 0.114.0
- Added a Settings screen, reached by a gear next to your name in the menu drawer.
  It lists what's coming — Appearance (dark mode + colour themes), Profile (photo,
  framing, your colour), and Notifications — which roll out over the next updates.

## 0.113.0
- Offline optimism now covers Workouts: marking today's workout done, taking a rest
  day, undoing it, and logging a workout all update instantly — on the workout screen
  and on the Home dashboard — survive navigation/restart offline, and reconcile on
  sync. (Building/editing workouts and plans stays online-only, since their structure
  is generated server-side.)

## 0.112.0
- Offline changes that cancel each other out no longer leave a trace: if you add
  something offline and then delete it before reconnecting, both are dropped, so
  nothing syncs and the item can't reappear. Works across reading, groceries, school,
  money and the calendar.

## 0.111.0
- Offline optimism now covers the Calendar: adding, editing and deleting events show
  right away (across day/week/month views), survive navigation/restart offline, and
  reconcile on sync. An event you add for today also lands on the Home agenda.

## 0.110.0
- Offline optimism now covers Money: adding, editing and deleting transactions, and
  approving / unapproving (including approve-all and the Bible-reward approvals) all
  update instantly, survive navigation/restart offline, and reconcile on sync. The
  per-person balance figures are computed on the server, so they catch up on the next
  sync while the ledger itself updates right away. (Setting starting funds stays
  online-only, since it re-computes balances.)

## 0.109.0
- Offline optimism now covers Groceries: adding items (typed or from the catalog),
  ticking them off, moving them between stores, removing them, and finishing a
  shopping run all update instantly, survive navigation/restart offline, and
  reconcile on sync.

## 0.108.0
- Offline optimism now covers Bible: marking a plan day, marking a book's chapters,
  bulk-marking books, and deleting a plan all update instantly (the coverage grids
  fill right away), survive navigation/restart offline, and reconcile on sync.
  (Creating a plan is still online-only — its schedule is generated server-side.)
- Reworded the offline message shown when a page was never loaded: "You're offline
  — this page hasn't been cached yet."

## 0.107.0
- Offline reliability: any change you make offline now reliably appears on the
  screen you're on (and reconciles on sync) — the visible page re-derives itself
  from the pending-changes queue whenever it changes, so a change can no longer be
  queued without showing.
- School assignments you add offline now also show on the Home dashboard (under
  School), and ticking the day's Bible reading on Home is instant too.

## 0.106.0
- Offline optimism extended to Reading (add/edit a book, set your page, finish,
  shelve, delete — all instant and durable offline) and to the chore actions on
  Home (claiming an up-for-grabs chore and tapping an always-open chore done). Both
  survive navigation and restarts offline and reconcile on sync.

## 0.105.0
- Offline optimism now covers School: adding work, ticking it off, renaming, and
  deleting all update instantly and survive navigation and app restarts while
  offline, then reconcile automatically once you're back online. The page also
  refreshes itself the moment a change syncs.

## 0.104.0
- A task you add offline now also shows immediately on the Home dashboard (under
  Tasks), not just the Tasks page — and it survives navigation and app restarts
  until it syncs, same as before.

## 0.103.0
- Offline changes now survive navigation: a task added or ticked off offline stays
  put when you leave the Tasks/Home screen and come back, instead of vanishing until
  it syncs. And once you reconnect, the screens refresh themselves the moment the
  change syncs — no more navigating away and back to see it.

## 0.102.1
- Fixed the loading spinner hanging when opening a screen for the first time while
  offline — it now fails fast to a clear "you're offline" message with Retry, and
  no request can hang for more than 20s.
- Adding a task now shows it immediately (optimistically), online or offline,
  instead of only appearing after it syncs.

## 0.102.0
- Offline (phase 3): ticking a task off now updates instantly — on the Home
  dashboard and the Tasks page — even offline, instead of waiting for the change
  to sync. Online it still refreshes the day's totals right after; offline the
  tick sticks and the change is queued. A genuine failure reverts the tick.

## 0.101.0
- Offline: fixed the "You're offline" bar getting stuck (or not appearing) until
  you reopened the app. Connectivity is now tracked live from the system's network
  events, so the bar shows and clears within a second of losing/regaining a
  connection — no relaunch or manual refresh needed.

## 0.100.0
- Offline support (phase 2): changes you make while offline (ticking things off,
  adding, editing) are now saved and sent automatically once you're back online,
  instead of being blocked. The bottom bar shows how many changes are waiting and
  a "Syncing…" state while they upload; screens refresh to the real result when
  it's done. The queue survives closing the app.

## 0.99.0
- Offline support (phase 1): screens now keep showing their last-synced data when
  you lose connection, with a slim "You're offline" bar at the bottom. Reads fall
  back to a local cache of the last successful response for every screen; changes
  (ticking things off, adding, etc.) wait until you're back online with a clear
  message. The cache is cleared on sign-out so a device never shows a previous
  user's data.

## 0.98.0
- Consistency: every pop-up now uses the app's animated dialog (converted the last
  stock AlertDialogs in Home, Calendar, Bible, and the workout wizard).
- Hid the Game time section from the drawer (kept for a future enhancement).

## 0.97.0
- Tasks: new checkbox-style Tasks icon (clearer vs Chores). Assign-task example
  text now reads "Wash the car".

## 0.96.0
- Tasks: new section plus an "assign a task" button (+) on the Home screen. The
  wizard asks who it's for, the task name, and an optional due date (calendar
  picker) — the task then shows on that person's Home until done. The Tasks page
  lists tasks by person (a child sees only their own), open and completed, with a
  "Show/Hide done" toggle. You tick off your own tasks; parents view the kids'.

## 0.95.0
- School: the Add school work wizard now shows its form on a white card (matching
  the workout wizard) instead of on the bare background.

## 0.94.0
- School: "Add school work" is now a full-screen wizard opened with + in the top
  bar (with a calendar date picker). Parents/admins view children's work only —
  no tick-off or delete. On your own work, a top-right Edit button lets you rename
  or delete items (with a confirm), then Done to save; tick items off when not
  editing.

## 0.93.0
- School: new section. See each student's classes, open assignments/tests grouped
  by class (with due dates and late flags), and per-term progress. Add work, tick
  it off, or remove it. A child sees only their own; a parent sees their kids too
  (and can add/complete/remove for them).

## 0.92.0
- Family goal: the card on the Characters page is now tappable and opens a full
  co-op screen — see each kid's season-tier progress toward the goal, browse
  reward proposals and vote, and propose your own. Parents/admins can also
  select, grant, or remove rewards.

## 0.91.0
- Characters: the Hatch icon is now a plain egg with a single crack across the
  middle (removed the side lines), and a bit bigger.

## 0.90.0
- Characters: the Hatch egg icon is bigger and clearer (matches the reference),
  and the Hatch/Deepen/Gallery button icons are a bit larger overall.

## 0.89.0
- Characters: the Hatch button now uses a cracking-egg icon instead of a plus.

## 0.88.0
- Gallery: locked creatures now show an era silhouette for every era (Modern,
  Toon, Arcade, Dragon, Vintage, Wartime), with a generic fallback — no more
  plain "?".

## 0.87.0
- Characters: the top now reads "Season · <name>".
- Gallery: locked creatures show an era silhouette placeholder (Modern, Vintage,
  Dragon) instead of a plain "?"; other eras still use "?" until art is added.

## 0.86.0
- Characters: the top now shows the season name (not "Characters"); the XP bar
  under the creature is the segmented, colour-by-domain bar from the web; and the
  Hatch / Deepen / Gallery buttons are matching cards below the character card,
  shown only when they apply.
- Gallery: browse your collection by era — unlocked creatures show their art
  (tap to enlarge), the rest are mysteries with a rarity-coloured slot.
- Companion sprite endpoint made more robust (should fix the creature not showing).

## 0.85.0
- Characters: the companion sprite now renders (fixed image sizing), with a
  progress bar under it. Added the Family goal card at the top, and the hatch
  buttons under the creature when your egg is ready ("Hatch a new companion" and,
  if you already have one, "Deepen instead").

## 0.84.0
- Startup: the logo + καιρός screen now shows for about 2 seconds on launch.
- Characters: new section mirroring the web personal view — your companion
  (creature or incubating egg), level & XP, season tier, per-domain stat bars,
  streak and badges, and mastery titles. You only ever see your own character.

## 0.83.0
- Workouts: the Create / Edit button now shows "HIIT/CrossFit" beneath it.
- Create / Edit wizard: each step now sits on a white card (matching the review
  page), and opening the saved-workout dropdown (or tapping elsewhere) closes the
  keyboard so the list is visible.

## 0.82.0
- Create / Edit workout is now a step-by-step wizard (HIIT/CrossFit): 1) name
  (new or pick one to edit, rename or delete), 2) exercises (add, add/edit custom),
  3) instructions (with an "example: 100 thrusters…" hint), 4) a review of the
  whole workout before saving. The time cap was removed.

## 0.81.0
- Chores avatars: the coloured ring is thinner on small avatars.
- Workouts styling now matches the rest of the app: the main Workouts page, Browse
  workouts, the weight calculator, recent workouts, and the plan editor use the
  standard page background with white cards (buttons, graph, today, recent, and
  each plan day are on white cards).

## 0.80.0
- Reading: saving a page now clears the input (the cursor stops blinking and the
  keyboard closes) and the Save button turns lighter and reads "Saved ✓".
- Startup screen shows the logo with "καιρός" (Koine Greek for kairos) beneath it, set
  in Gentium Plus.
- Avatars: the side-menu profile now has the person's coloured ring, and profile
  icons on the chores page use a coloured ring instead of a solid colour fill —
  matching the web.

## 0.79.0
- Deleting a shopping item now asks to confirm and names the item, so it's
  harder to remove something by accident.
- You can only delete items you added — no delete button on other people's
  items. Parents and admins can delete anything. (Changing an item's store is
  still open to everyone.)

## 0.78.0
- Napkins, paper towels, bottled water, and protein now show real picture icons
  (bundled artwork) instead of a box.
- The add wizard's item list is sorted alphabetically. (Saved/shopping lists are
  alphabetical too, from the server.)

## 0.77.0
- Item icons: napkins and bottled water now show a small drawn glyph instead of
  a generic box (there's no emoji for either).
- The add wizard has a white background.
- Editing the list: an edit (pencil) icon at the top-right of the Groceries page
  turns on edit mode for the whole list. While editing, every line shows a
  change-store button (saved items) and a delete button; tap Done to finish.
  Items no longer delete on a stray tap outside edit mode.

## 0.76.0
- Add item is now a full-screen page: search the whole catalog (so you reuse an
  item instead of duplicating it) or add a new one, then pick a store. Matching
  is case-insensitive on the server, so "napkins" and "Napkins" are one item.
- Items no longer delete on a stray tap. Each item has an edit (pencil) icon;
  from there you can Change store (pop-up of stores) or Delete. Change store is
  hidden while an item is in an active shopping run.

## 0.75.1
- Groceries add matches the web: start typing and it suggests items you already
  have (with their icons) so you don't create duplicates, plus one-tap **Common**
  items when the box is empty. Picking a suggestion uses its remembered store;
  a brand-new item asks which store (pre-selecting its usual one, skipped when
  there's only one store).

## 0.75.0
- Groceries: the shared family shopping list is now in the app. See the saved
  list grouped by store, add an item (its store is remembered from the catalog,
  and the picker is skipped when there's only one store), tap **I'm going
  shopping** to pick a store and start a run, tick items off as you go with a
  live progress bar, and finish with **Done shopping** — bought items drop and
  the rest go back on the list. Shopper defaults to you. Store and catalog
  editing stays on the web.


## 0.74.2 — Reading: page-you're-on + white pop-ups
- Reading now works by the page you're on: enter what page (or chapter) you're up
  to and how far you've read is figured out from that for the Scholar stat —
  paging back and forth never double-counts, each page counts once. Mark finished
  completes the book to 100%.
- Bookmark was dropped as redundant with Shelve (both just moved a book to the
  shelf and kept your place). The Bookshelf is now To read / Read, and a shelved
  book shows where you left off so you resume there. Edit a book to correct the
  page you're on.
- All pop-ups are now a uniform white (removed the faint teal tint on dialogs).

## 0.74.1 — Reading (leisure book-tracker)
- New Reading section, strictly your own — no one sees anyone else's books.
- Add a book with an optional author and a size in pages and/or chapters (at
  least one; if you give both, progress tracks pages and the chapter count shows
  as a note). Log how much you read today; it feeds the Scholar stat.
- Set a book aside two ways: **bookmark** it to keep your place and resume later,
  or **shelve** it to save for later. The Bookshelf groups everything into To
  read / Bookmarked / Read; "Move to reading" (or "Reopen") brings a book back and
  resumes from your last logged page. A bookmarked book shows where you left off.
- Removing a book asks first.

## 0.73.0 — Money admin + home reminder
- Parent admins can now manage money from the phone: approve or unapprove filed
  transactions (single or all at once), edit or delete any transaction, and set
  a person's starting funds — everything the web Money admin does except the
  one-time CSV import. Approvals on the shared wall tablet still use the PIN.
- The home dashboard shows an amber reminder when money needs attention
  (transactions to approve and/or Bible-reading rewards ready); Review opens Money.
- Bible-reading reward approvals now use the amber/orange styling from the web.
- Adding a transaction is less cramped: Type, Category, For, and the frequent-
  payment picker now open a quick pop-up instead of an inline dropdown. A child
  only ever files for themselves (their name is filled in automatically).

## 0.72.0 — Money
- New Money section: per-person ledger with running balances, add a deposit or
  payment (lands pending, balance moves right away), and search your transactions.
  A single person collapses the people selector automatically.
- Parent admins can approve the month’s Bible-reading rewards right from the phone
  (per person or all at once), with a confirm pop-up — no PIN needed.

## 0.71.2 — Week view names on one line
- Week view event names now show on a single line with “…” when too long, instead of a
  word breaking into an ugly fragment on the next line (e.g. a lone “p”). Day and 3-day
  views keep two lines since their columns are wider.

## 0.71.1 — Week view event text
- Week view now uses a smaller chip font so more of an event name fits (many names
  now show in full over two lines), with a clean “…” when a name is still too long —
  instead of names breaking awkwardly across rows.

## 0.71.0 — Calendar colour picker rework
- Calendar colour settings: "Now line" is now "Current time", with a bright bold
  palette (blue, red, orange, black, white, etc.) so it's easy to see.
- More diverse colours in the custom-colour palette.
- The colour picker now confirms before applying: tap a colour to select it (it gets
  a teal ring), or pick Default (its colour shown beside it, teal-ringed when chosen),
  then Confirm or Cancel at the bottom.

## 0.70.1 — 3-day view scrolls as one grid
- Rebuilt the 3-day view as a single two-way-scrolling grid: one shared vertical
  scroll for all three days (they no longer drift apart on fast flings or at the top/
  bottom edges), with day-by-day horizontal snapping and frozen day headers + hour
  axis preserved.

## 0.69.5 — Attendee names left-align
- When an event has multiple people, their names now start from the same position
  (left-aligned) instead of right-justifying.

## 0.69.4 — App attendance marker true baseline alignment
- The app now baseline-aligns the attendance marker to the name (reporting the icon's
  baseline as its bottom edge), matching the web, so the marker's bottom sits on the
  name's baseline instead of floating high.

## 0.69.3 — Attendance marker sits on the name baseline
- Redrew the person marker to fill its box to the bottom so, bottom-aligned, its
  visible bottom lines up with the bottom of the name (matches web, which now
  baseline-aligns the marker).

## 0.69.2 — Attendance marker alignment
- The attendance marker now bottom-aligns with the name text (and the person glyph
  sits lower in its box so its visible bottom lines up), on the app and web.

## 0.69.1 — Attendance icon polish
- Moved the attendance marker to the left of each name.
- Redrew the person markers so the check / X / ? sits higher and centered, with a
  fuller body, instead of looking cut off at the bottom.

## 0.69.0 — Per-person attendance markers
- Sport events now show a per-person marker: a green check-person for attended, a red
  X-person for did not attend, and a light-grey question-person when it's not answered
  yet. One marker per person.
- Agenda events, home schedule cards, and event details now list one name per line,
  each with its own marker (family events just show "Family", no marker).

## 0.68.7 — Fix home not loading on first open
- The dashboard now loads on first open again. 0.68.6 removed the old load trigger
  and only reloaded on return; since the ViewModel doesn't load in init, first open
  spun forever. It now loads on first show and on every return.

## 0.68.6 — Reliable dashboard refresh on return
- The home dashboard now reloads when you come back to it (e.g. after logging a
  workout on another screen) via a navigation signal instead of the unreliable
  ON_RESUME hook, so today's counts stay current.

## 0.68.5 — Apply the state-collection fix app-wide
- Converted every screen from lifecycle-tied state collection to plain
  collectAsState(), so the "screen frozen after navigating away and back" bug can't
  appear anywhere else (chores, bible, calendar, all workout screens, etc.), not just
  the home dashboard. Recorded as a standing rule in DECISIONS.

## 0.68.4 — Home workout menu opens reliably after navigation
- Root cause fix: the dashboard state was collected tied to the screen lifecycle,
  which stopped updating after navigating away and back, so tapping the workout did
  nothing until an app restart. It now observes state while the screen is on-screen
  regardless of lifecycle, so the menu opens every time.

## 0.68.3 — Home workout menu is now a reliable dialog
- Replaced the home workout bottom sheet with the shared animated dialog. The sheet's
  window was leaking across navigation (popping up on the wrong screen and freezing);
  the dialog opens every time you tap and disposes cleanly when you navigate away.

## 0.68.2 — Home workout sheet reliably reopens
- Fixed the workout action sheet not sliding up after navigating around the app and
  returning to the dashboard: the sheet is now explicitly animated open and rebuilt
  fresh on every tap, so it no longer needs an app restart.

## 0.68.1 — Log wizard + did-not-attend everywhere
- "Log a different workout" is now "Log something else": a button that opens a
  step-by-step wizard — pick type, then (weights) muscle group → exercise → log,
  (running/rowing/etc.) straight to the value, (HIIT/CrossFit) pick workout → result.
  Much less scrolling than the old stacked dropdowns.
- "Did not attend" now shows on the home dashboard (schedule row + its popup) as well
  as the calendar detail and agenda.

## 0.67.0 — Did not attend, home workout menu, log tidy-up
- Answering "No" to "did you attend?" now shows "Did not attend" in red on the
  event detail, and a red marker beside the person on the agenda.
- Home workout menu: removed "Mark as done" (Log workout covers it); the menu now
  slides down before the log screen opens and reliably re-opens next time.
- The "today's max" hint now only shows for weight logging (not times/reps).

## 0.66.0 — Log a HIIT/CrossFit workout by name
- "Log a different workout" now shows "HIIT/CrossFit", and picking it lists your
  named workouts — the shared library (admin, incl. Hero) plus your own — instead
  of loose movements. Logging one records the result its type calls for.

## 0.65.0 — Share icon, calculator label, smoother pop-ups
- Proper Material “share” node icon on the browse cards.
- Pop-up dialogs now ease in smoothly (fade + gentle scale from centre) without the
  first-frame stutter.
- "Weight calc" is now "Calculator".

## 0.64.0 — Share to many, smoother pop-ups, HIIT logging option
- Share a workout with more than one person at once (checkboxes), with a cleaner
  share arrow icon on the browse cards.
- Pop-ups (share, confirmations) now ease in with a soft fade + scale, matching the
  roll-down menus — via a reusable animated dialog.
- "Log a different workout" now offers HIIT/CrossFit, and all its dropdowns use the
  same smooth roller as the Create / Edit form.

## 0.63.0 — Event delete rules, workout share icon, custom-exercise editing
- Admin/system events (holidays, profile birthdays, school work, family events,
  subscribed calendars) no longer show a delete icon in their detail.
- Browse workouts: your personal workouts now have a Share icon on the right
  (pick a person to send them a copy); deleting a workout is done from Create / Edit.
- Create / Edit: a new "Edit custom exercises" button lets you rename or delete your
  own custom exercises, each with a confirm.

## 0.62.1 — Create / Edit workouts
- The workout button is now "Create / Edit". The name box lists your saved workouts:
  pick one to load it (read-only), tap Edit (top right) to change any field including
  the name, with Delete + confirm; or type a new name to build one.
- Exercises come from the HIIT/CrossFit pool only; custom exercises you add go into
  that pool for you alone. "Movements" is now "Exercises", "Notes" is "Instructions".
- The time cap now shows only for the types that use one (minutes for AMRAP, seconds
  for timed stations) and is hidden otherwise.
- Type and exercise dropdowns now roll open and closed smoothly.

## 0.61.2 — Personal workouts
- New "Create workout" button (bottom actions are now one even grid) opens a form to
  build your own HIIT/CrossFit workout: name, type, optional cap, movements with
  reps/weight/distance, and notes.
- Add custom movements right from the form; they show only in your own menus.
- Browse workouts now has a "Personal" section under the shared library. Tap one of
  your workouts to Share it with someone (they get their own copy) or Delete it.

## 0.60.0 — Agenda date sliding
- The agenda now slides left/right to change day like the other views (snap, fling,
  Today, and the month dropdown all work), with neighbouring days pre-fetched.

## 0.59.1 — Home event popup + calendar settings bar
- Tap a schedule item on the home dashboard to open a centered detail popup with
  everyone on the event, time, location and notes.
- Event details (calendar) now show location and notes too.
- The calendar settings drawer now dims the status-bar strip like the main menu.

## 0.58.0 — Calendar detail + agenda + graph
- Event details (tapping an event) now list all the people on it, or "Family".
- Agenda: heading now reads "Sunday 6" and turns teal on today; the top shadow
  shows here too.
- Workout graph: darker gridlines, with solid lines at the quarter marks and
  dashed lines between so it's easier to read values off the scale.

## 0.57.0 — Shared event names + smarter times
- Shared events now list everyone they belong to — both names on the home
  dashboard card and in the agenda, "Family" for family events, and "Name +N"
  when too many to fit. The agenda now shows the name(s) on the right, like the
  home dashboard.
- New events default to the top of the current hour, and the end time now follows
  the event type's default length (set in admin) — or one hour if none — and
  updates automatically when you change the start time or the type.

## 0.56.0 — Plan wizard fixes
- Book picker now matches the manual-log page: grouped, colour-coded chips, with
  Whole Bible / Whole Old Testament / Whole New Testament buttons.
- Reordering is its own step and the drag no longer gets stuck (the list only
  commits the new order on drop; other books slide to show where it lands).
- Editing an existing plan now shows it first with Edit / Delete (delete confirms);
  Edit opens the wizard pre-filled with the plan's books.

## 0.55.0 — Reading plan builder
- Building a personal reading plan is now a 3-step wizard: pick books and
  drag to reorder them, choose the pace (chapters per day or finish by a date)
  with a start date, then preview the generated schedule before creating it.

## 0.54.0 — Personal reading order
- On the personal reading page the reading deck (days) is now at the top, matching
  the family layout — deck, then Edit / Log buttons, then "Your reading" and the rest.

## 0.53.1 — Personal reading redesign
- The personal reading view now mirrors the family view — a reading deck of your
  plan's daily passages plus coverage — once you've created a plan.
- Two buttons up top: Create/Edit plan and Log. The plan editor and the reading
  log each open on their own page (white card) instead of stacking inline, and the
  "Manual checklist" label is gone.

## 0.52.0 — Home sport prompt + Bible tabs
- The home dashboard now shows "Did you do X?" for a sport event that just
  finished, with Yes / No — same as the web.
- Bible reading tabs now read "Family" / "Personal", and the unselected tab is
  clearer.

## 0.51.2 — 3-day snap, properly fixed
- Rebuilt the 3-day slider on a snapping list instead of the custom fractional
  pager, which was mis-snapping back a day when a forward swipe got near the end.
  It now lands on the day you drag toward at any distance.

## 0.51.1 — 3-day snap fix
- Fixed the 3-day view snapping back a day when you advanced a swipe almost all the
  way: the incoming day wasn't composed yet so the pager mis-measured the snap.
  Neighbouring days are now pre-composed.

## 0.51.0 — 3-day finger-follow (Slice 3)
- 3-day view now slides day-by-day under your finger with the frozen time column,
  like day and week: three days show at once, a swipe snaps one day over, and
  neighbouring days are pre-fetched so they slide in populated. Today and the
  month dropdown work here too. That completes the calendar's finger-follow paging.

## 0.50.2 — Today + dropdown swipe fixes
- Today now works on the first tap in day/week/month (it was reading the old date
  before the reload landed, so the first tap did nothing and a second was needed).
- The month dropdown no longer jumps back and forth before settling when you swipe
  between months — same underlying cause.

## 0.50.1 — Week frozen column + Today slide fix
- Week view now has the frozen time column like the day view: the hour axis and
  day/date headers stay put while only the days slide.
- The column line now runs the full height (through the header) on day, 3-day and
  week — with the date beside it on day, blank on 3-day/week — at the same weight
  as the grid lines.
- Fixed Today: it now actually slides back in the right direction instead of
  jumping and sticking a day/week/month short (the settle handler was cancelling
  the animation).

## 0.50.0 — Today slide + week pager
- Tapping Today now slides quickly back to today in the correct direction instead
  of jumping (across day, week, month, and the month dropdown).
- Week view is now a finger-follow pager too (swipe left/right, snap, fling), with
  neighbouring weeks pre-fetched so they slide in populated. (3-day is next.)

## 0.49.1 — Month scroll directions
- The main month view now pages up and down (not left/right).
- The month dropdown in day/3-day/week views is now its own left/right
  finger-follow pager — grab and slide between months, snap to the nearest,
  with neighbours pre-fetched. Picking a day or landing on a new month navigates
  the view behind it.
- Pager caches now persist across navigation (cleared only after you add/edit/
  delete an event), so paging stays smooth.

## 0.49.0 — Top shadow + month pager
- Replaced the line under the expanded month dropdown with a soft shadow along the
  top of the day/3-day/week content — it stays whether the month is expanded or
  collapsed, like the month is floating above.
- Month view is now a finger-follow pager too (swipe left/right, snap, fling), with
  neighbouring months pre-fetched so they slide in populated. (Week and 3-day get
  the pager next.)

## 0.48.0 — Day view layout + time labels
- Hour labels now read "1 AM", "12 PM", etc. (all time-grid views).
- Day, 3-day and week now open near the current hour instead of pinned at 1 AM.
- Day view reworked: the time column and the day/date on the left are frozen and
  don't slide; only the day's hours slide left/right. The top row (date + all-day
  events) is frozen when scrolling up/down; all-day events, or "No events" when a
  day is empty, slide in with each day.

## 0.47.0 — Day view finger-follow (Slice 1)
- Day view now slides under your finger and snaps to the day you release on, with
  neighbouring days pre-fetched so they appear populated as they slide in. A quick
  flick flips to the next day. (Week, 3-day and month keep the previous swipe for
  now — they get the same treatment in the next slices.)

## 0.46.4 — Month grid lines
- Month grid lines are now single thin 1px lines (they were per-cell borders that
  doubled up at shared edges, making them look heavier than the other views).

## 0.46.3 — Month dropdown
- The month dropdown now rolls open and closed with a smooth animation instead of
  jumping, and stays open after you pick a day (collapse it with the month name).
- Swipe the open mini-month left/right to move between months.
- The main month view pages left/right again.

## 0.46.2 — Calendar swipe polish
- 3-day view now slides one day at a time, so you can shift by a day or two.
  Day and week still advance a full period.
- Month view now pages by swiping up and down instead of left and right.
- Lightened the month grid lines (other views' lines are unchanged).

## 0.46.1 — Calendar colour model
- Calendar colours are now a simple System / Custom choice. System follows the
  shared settings with nothing to change; Custom greys out everyone else's
  events automatically and lets you set your own colours for the now-line, event
  kinds, holidays, the family calendar, custom event types and subscriptions.

## 0.45.1 — Calendar polish
- Lightened the grey page background a touch.
- Darkened the calendar grid lines a little more, added a permanent divider
  between the day headers / all-day events and the hour grid, and gave the
  current-day column (and month cell) a subtle tint in every view.
- The calendar settings menu now matches the main sidebar: narrower, a rounded
  top corner, and aligned to the top edge.

## 0.45.0 — Calendar colour personalization
- New "Personalize colours" section in the calendar settings: choose how other
  people's events look (their colour / one grey / family scheme), and set your
  own colours for event kinds, holidays, event types and subscribed calendars.
  Each colour falls back to a sensible default until you change it.
- The workouts page is back to a white background.
- Calendar grid lines are a little darker.

## 0.44.1 — Calendar background
- The calendar page is back to a white background (the new grey page background
  made the grid hard to read).

## 0.44.0 — Event editor redesign + card fix
- Reworked the event editor: a borderless bold "Add Title", the all-day toggle
  and start/end date-time with no boxes, and full-width divider lines between the
  remaining sections.
- The type, calendar, time zone and repeat pickers now open a full screen with
  radio buttons instead of a dropdown; repeat shows a repeat icon and defaults to
  "Does not repeat".
- Cards are now properly white (the previous fix set the wrong theme role, so
  cards blended into the background); progress bars use a neutral grey track.

## 0.43.1 — Card colours
- Cards are now white (they were picking up a stray purple tint from unset theme
  colours) on a light-grey page background, so sections stand out clearly.
- Today's schedule shows a divider line between events.

## 0.43.0 — Home in cards
- Home sections (tasks by category, up for grabs, always open, today's schedule)
  are now grouped into cards so the different sections are easier to tell apart,
  matching the web.

## 0.42.0 — Event editor date/time
- Reworked the event editor: date and time sit at the top under the title as two
  lines (start, end) — tap the date to open the calendar, tap the time to open the
  clock. You can now give an event a different end date, too.

## 0.41.0 — Edit an event's type, calendar & people
- Editing an event now lets you change its type, its calendar (yours vs family,
  for parents/admins), and who it's shared with — not just the title and time.

## 0.40.0 — Share events with people
- When creating an event you can now share it with other people ("Share with"),
  so it shows on their calendars too.

## 0.39.0 — Event types & family calendar; birthdays
- New events can now be a chosen type — Appointment, Class, Work shift, Birthday,
  Other, or one of your family's custom types.
- Parents and admins can add an event to the family calendar (everyone else adds
  to their own). Birthdays: anyone can add one to their own calendar; adding to
  the family calendar, and editing any birthday, is parent/admin only.
- Picking Birthday sets it all-day and yearly automatically. Auto-generated
  profile birthdays stay read-only.

## 0.38.0 — Edit repeating events; smarter default time
- You can now edit a repeating event. On save it asks whether to change just
  this event or all of them (changing all is parent-only).
- New events now default to starting at the current time (rounded up) instead of
  9 AM, so you're not creating events in the past.

## 0.37.0 — Delete one occurrence of a repeat
- Deleting a repeating event now asks what to remove: just this event, this and
  the following ones, or all of them.

## 0.36.0 — Repeating events
- New events can now repeat: choose Daily, Weekly, Monthly or Yearly when
  creating one. (Editing a repeat, or changing just one occurrence, is coming
  next; deleting a repeat removes the whole series for now.)

## 0.35.0 — Full-screen event details & editing
- Tapping an event now opens a full-screen view (instead of a small pop-up): a
  colour bar and title, the date, the time with duration, whether it repeats, and
  the calendar it belongs to — with edit and delete in the top bar.
- You can now edit an event (title, all-day or times, date, location, timezone).
  Repeating events and birthdays aren't editable yet and stay parent-only to
  delete.

## 0.34.0 — Delete calendar events
- Tap any event (in any view) to see its details — time, location, who it's for,
  and whether it repeats — and delete it from there.
- You can remove your own and family events; repeating events and birthdays stay
  parent-only, and subscribed-feed events point you to unsubscribing instead.

## 0.33.0 — Today's schedule on Home
- Home now shows "Today's schedule" at the bottom: the whole household's events
  for the day (all-day first, then by time), each with its colour, time/location,
  and who it belongs to.

## 0.32.0 — Add calendar events
- The "+" button is back on the calendar: create an event with a title, all-day
  or a start/end time, a date, and an optional location.
- When your phone and home are in different timezones, you can choose which
  timezone the event's time is in (default home) — the calendar then shows it at
  the right local time wherever you are.
- Recurring events, inviting other people, event types, and editing existing
  events are coming next.

## 0.31.0 — Calendar month grid & settings drawer
- Month view: every day is now the same size and the grid fills the screen,
  instead of days growing with how many events they have.
- Calendar settings now slide in from the right. The view chooser sits at the
  top with icons and the current view highlighted (tap to switch); a new
  "Default view" option lets you pick which view the calendar opens to — a
  specific one or your last-used ("Last view").
- All event filters (family, school work, people, subscriptions) use checkboxes
  now, grouped into "My calendars" and "Other calendars".

## 0.30.0 — Calendar layout rework
- Cleaner calendar top bar: the redundant "Calendar" title and the prev/next
  arrows are gone. The heading now shows a single month name you can tap to drop
  down a month grid (with event dots) and jump to any day; tap again to close.
- A "today" button showing today's date returns you to today, and a new settings
  button holds the view chooser (Agenda / Day / 3-day / Week / Month) and all the
  filters (people, family, school work, subscriptions).
- Month view now shows event chips (like the web), always titled with one month
  and greying the neighbouring months' days.

## 0.29.1 — Calendar travel timezones
- When your phone is in a different timezone from home, timed events now shift to
  show at the wall-clock time they actually happen where you are (e.g. a 9 AM
  home event shows at 10 AM one zone east), and the "now" line follows your phone.
- At home (phone and home in the same zone) nothing changes. All-day events never
  shift.

## 0.29.0 — Calendar filters & timezone fix
- New Filters panel on the calendar: choose which people to show, toggle Family
  events and School work, and pick which subscribed calendars appear. Your
  choices are saved and shared with the web.
- The "now" line is now placed in the household's timezone, so it stays correct
  even if your phone is set to a different zone.

## 0.28.0 — Calendar time-grids
- Calendar now has Day, 3-day, and Week time-grid views with an hour axis, an
  all-day strip, a live "now" line, and side-by-side layout for overlapping
  events. Pick a view from the menu at the top.
- Swipe left/right anywhere on the calendar to move to the next/previous day,
  week, or month (the arrows still work too).

## 0.27.0 — Calendar (Month & Agenda)
- New Calendar section (read-only for now): an Agenda view of a day's events with
  prev/today/next, and a Month grid with coloured event dots — tap a day to open
  its agenda. Events use the colours and filters you've set on the web.
- Time-grid views (week / 3-day), adding and editing events, the options drawer,
  and colour controls are coming in later updates.

## 0.26.2 — Up for grabs & always-open on Home
- Home now shows household chores anyone can pick up: "Up for grabs" (shared
  chores and any chore released to the household) with a Take it button, and
  "Always open" chores with a Done button. Taking or tapping one logs it to you.
- Always-open chores on a cooldown show "Not back yet" until they're available.

## 0.26.1 — Personal reading on Home
- When you have a personal reading plan, the day's reading now shows on Home in
  the Bible reading section as "Personal bible reading", ready to tick off — no
  separate screen needed. Create or change your plan on the Bible reading page.

## 0.26.0 — Chores
- New Chores section: a read-only household overview mirroring the web chores
  page. Shows a pause banner when chores are paused, "This week" (each person's
  due/done/open/missed), the "Weekly rotation" day-by-day (past-due in red, a
  green check when done), "Always open" tap-counts, and "Shared chores" status
  with a completion tally.
- Parents and admins see the whole household (themselves and every child);
  everyone else sees just their own summary and rotation. Always-open and shared
  chores are shown to everyone.
- Completing chores stays on Home, as before — this page is the overview.

## 0.25.1 — Bible reading fixes
- Fixed: the "Personal Progress" tab now works — tapping it switches to your own
  coverage, plan and checklist (it was inert before).
- Renamed "Mark what you've read" to "Manual checklist", and removed the small
  explanatory notes under it and "Your plan".

## 0.25.0 — Bible reading
- New Bible reading section, to full parity with the web personal view. Two tabs:
  - Family Progress: the reading deck (swipe or use the arrows through the days,
    with a "Back to today"), how many days are left in the family plan, and the
    Old/New Testament and by-group coverage bars.
  - Personal Progress: your own coverage; "Your plan" — create a personal
    reading plan (pick books, a start date and chapters/day, with a live chapter
    and day estimate) or work through the one you have, ticking each day off
    (deleting a plan is confirmed and keeps your read chapters); and "Mark what
    you've read" — tick whole books or open a book to mark individual chapters,
    plus quick "Mark Old/New Testament read" and "Clear hand-marked".
- Backed by the new GET /api/v1/reading aggregate and the reading write endpoints
  (plan, plan/delete, mark, books, books/bulk); /me now carries your colour.

## 0.24.1 — Avatar position
- Avatars now honour the web's position/zoom adjustment (the API now sends
  avatarPosition and the app applies the same transform), so a centred photo
  matches the web instead of showing the raw crop.

## 0.24.0 — Avatar photos
- Uploaded avatar photos now display in the app (nav footer), loaded over the new
  device-authed /api/v1/avatars endpoint via a token-aware image loader. Falls
  back to the emoji/initials when there's no photo or it can't load.

## 0.23.0 — Edit plan step 3: Rotation + add-refresh fix
- Fixed: adding a workout to a day now refreshes the card immediately (a
  status-only response was failing to parse and skipping the reload).
- New Rotation builder (Edit plan -> Rotation): start/stop a rotation, toggle
  fixed rest weekdays, see the next 10 days, and build the cycle (add named or
  rest slots, reorder, remove). Backed by GET /workouts/rotation + start/stop/
  rest-days/add-slot/remove-slot/move-slot. Slot editing + anchor date come next.

## 0.22.0 — Edit plan (step 2: add workouts)
- The Edit plan "Add workout" button now opens a picker: choose a category (or
  Rest), pick a muscle group + exercises for weights (each with a "log a metric"
  toggle and metric), a named workout for HIIT, or a metric-only day. Backed by
  GET /workouts/plan/options and add-pool / add-hiit routes.
- Next: rotation mode (step 3).

## 0.21.0 — Edit plan (step 1: view, remove, rest, copy)
- New Workout plan editor (from the Edit plan button): the 7-day plan with each
  workout's name + detail, remove a workout, mark a day as rest, and copy another
  day's plan onto a day. Backed by GET /workouts/plan and rest/copy/remove routes.
- Next: adding workouts (the category -> exercise picker), then rotation mode.

## 0.20.0 — Workouts: This week + Browse
- The Workouts page now shows "This week" (your non-weights sessions grouped, e.g.
  "Punishers @ Gun Slingers 1\u00d7") between the graph and Today.
- New Browse workouts page (from the Browse button): filter Workouts / Hero WODs,
  each with its type, a Personal tag, and its details. Backed by new
  GET /workouts/week and GET /workouts/browse.

## 0.19.3 — Weight calculator: exact bar corners
- Matched the re-uploaded SVGs precisely: sleeves round only their outer corners
  (r2), collars r1.5, shaft r1, EZ shaft round joins with flat (butt) ends. The
  earlier version over-rounded every corner.

## 0.19.2 — Weight calculator: rounded bar corners
- Added the rounded corners from the Design art (the SVG export had flattened
  them to square). Correct proportions kept; every exposed corner/angle rounded.

## 0.19.1 — Weight calculator: use the real bar art
- Rebuilt the barbell to match the uploaded SVGs exactly: shaft half-width 49,
  11-wide collars, 89-long sleeves, flat corners, no end caps, the light outline,
  and the exact EZ-curl W-path. (The previous version used a wrong reconstruction.)

## 0.19.0 — Weight calculator
- New Weight calculator (from the Workouts page): tap plates to load a pair per
  side, pick the bar (45 / 15 / EZ), see the running total, and a scaled barbell
  drawing that mirrors the web — including the corrected EZ-curl bar. Tap a
  loaded chip to remove a pair; Clear resets. Bumpers / Steel / Fractional plates
  with real colours and sizes.

## 0.18.2 — graph scale fix
- Fixed the y-axis labels bunching in the corner; they now span the chart height
  and align with the gridlines and points.

## 0.18.1 — Workouts graph: fixes to match the web
- Graph now shows one tracked movement at a time, defaulting to today's weights
  (or the next day that has some). Tap the movement name below the chart to
  switch between your tracked movements.
- Fixed the left scale to round to nice steps (nearest 10 lb / 5 kg).
- Bigger points; tap one to see its date and weight. Removed the caption line.

## 0.18.0 — Workouts: progress graph
- The Workouts page now shows the weight-progress line chart at the top (max
  weight per day, per movement) with a tap-to-toggle legend, mirroring the web.

## 0.17.0 — Recent workouts: safer delete
- Removed the "Logged a mistake?" line. Deletes are now hidden behind an Edit
  toggle, and deleting asks to confirm (Cancel / Delete) — no accidental
  removals. Same change applied to the web.

## 0.16.0 — Log workout: "Log a different workout"
- The Log workout page now has the ad-hoc form below Today's plan: Type (Weights,
  Running, Rowing, Rucking, Sport, Stretching, Isometric) -> Record (metric) ->
  Exercise (from the shared pool for pool types) -> Result + unit -> optional Load
  and Notes -> Log workout. Backed by new `GET /workouts/pool` and
  `POST /workouts/log-custom`. (HIIT's dedicated builder comes later.)

## 0.15.0 — Log workout page matches the web
- The Log workout page now shows the "Today's plan" card: plan name, movement
  list, a "today's max" input per movement with its unit, and a Log <metric>
  button, plus the "Logging for <date>" line.
- Next: the "Log a different workout" section (ad-hoc type/exercise/result/notes),
  which needs the exercise-pool + custom-log endpoints.

## 0.14.0 — Workouts page restructured to match the web
- The Workouts page is now the launcher: TODAY (your plan) with Edit plan / Log
  workout / Rest·skip, then Browse workouts and Weight calculator, then a
  "Recent workouts →" link. Action buttons share one card style.
- Recent workouts moved to its own page with per-entry delete ("remove a mistake").
- Edit plan / Browse / Weight calculator are styled stubs for now; the graph and
  This Week (sports) land next.

## 0.13.0 — Workouts: recent history
- The Workouts page now shows a "Recent workouts" list below today's log, with
  each session's name, result, and date. Backed by a new workout history +
  weight-progress read; the progress graph uses the same data and lands next.

## 0.12.1 — Workouts: log planned workouts
- Fixed: the Workouts page now loads your planned workout (e.g. "Legs") and logs
  one value per movement, matching how workouts are actually scheduled — instead
  of only the (unused) per-exercise weekday model, which showed "nothing today".
- Empty state now reads "No scheduled workouts today."

## 0.12.0 — logout confirm + Workouts page (step 1)
- Signing out now asks to confirm (Cancel / Sign out) instead of logging out on
  the first tap.
- The Workouts section is now a real page (step 1 of full parity): today's
  scheduled exercises with inline weight/reps logging, plus mark done / rest.
  History, progress graph, weight calculator, browse, and plan/rotation are next.

## 0.11.1 — menu sits below the top bar
- The menu now starts right at the bottom edge of the status bar, with its
  rounded top-right corner in line just below it, instead of running up behind
  the top bar.

## 0.11.0 — rail slides, rounds, blurs
- The menu now slides straight in/out from the left (no more drop-down feel),
  with a rounded top-right corner.
- It runs full-height under the status bar, with a subtle darker shade over the
  status-bar strip so time/battery/wifi stay readable.
- Everything behind the menu blurs and dims while it's open.

## 0.10.2 — rail top/bottom polish
- The teal panel now starts just below the status bar (flat top above the logo)
  and runs to the bottom, which also cleans up the open animation.
- The version moved to the far-right of the bottom and content is inset from the
  navigation bar, so nothing is clipped by the rounded corner.

## 0.10.1 — nav polish + app icon
- The logo now stays put when the rail opens (status-bar-aligned header), so the
  menu unfurls out of the logo instead of the logo jumping up.
- Sign out is now the switch-arrows icon to the right of your name (expanded).
- Devices removed from the rail (it'll live in a future Settings menu); the
  collapse/expand control keeps a consistent spot in both states.
- The Kairos logo is now the app's launcher icon on the home screen.

## 0.10.0 — nav rail: width, collapse/expand, roll-out, light theme
- The rail now has two widths like the web: a narrow icon-only collapsed rail and
  a wider expanded rail with labels, with a collapse/expand toggle.
- Tapping the logo rolls the rail out from the top-left corner. It opens collapsed
  by default; expanding sticks across navigation and reopen until you collapse it
  or relaunch the app.
- The app now uses the single light Kairos design and no longer follows the
  phone's dark mode (the web has one design).
- Your emoji/initials avatar shows in the rail footer. Real uploaded photos need
  a token-authed avatar endpoint (they stay behind Authelia) — a later piece.

## 0.9.0 — Kairos look for the nav
- The nav rail now matches the web: the real Kairos logo (top-left, not a
  hamburger), your section icons ported from the web icon set, the sage sidebar
  colour, and an active row that turns white with the section's brand colour.
  Person name and app version sit at the bottom.

## 0.8.0 — navigation shell
- The top-left menu now opens a drawer with all your sections (Home, Calendar,
  Chores, Bible reading, Reading, School, Game time, Workouts, Groceries, Money,
  Characters), each in its section colour. Devices and Sign out moved into it.
- Home is the built page; other sections show a placeholder and get filled in
  one at a time — Workouts to full parity is next.

## 0.7.0 — log your workout
- Workout prompts now offer "Log workout": a screen to enter weight and reps for
  each of the day's scheduled exercises (prefilled with anything already logged),
  then save — which also completes the workout. Mark done / Rest day are still
  there for days with nothing to log in detail.
- Home refreshes when you return from logging.
- New endpoints: `GET /api/v1/workouts` and `POST /api/v1/workouts/log`.
- Non-weight metrics, multiple sets, and HIIT logging come in a later phase.

## 0.6.0 — your devices
- New Devices screen (top-right menu → Devices): see every device enrolled to
  your account, when it enrolled and last activity, which one is this phone, and
  revoke any you don't recognise. Backed by `GET /api/v1/devices` and
  `POST /api/v1/devices/{id}/revoke`.
- Home's sign-out moved into that overflow menu.

## 0.5.0 — re-login on password change
- If your account password changes, the app now asks you to sign in again while
  the device stays enrolled — no re-pairing. Backed by `POST /api/v1/auth/reauth`
  and a `reauth_required` response the app handles distinctly from a full sign-out.
- Passwordless child devices are unaffected.

## 0.4.0 — sign-in (layered login + code)
- People with a password now sign in (username/email + password) and then pair
  the device with a code — both factors, for the same person.
- Passwordless children still enroll by code alone (a parent provisions it from
  the admin panel); the "child device" link skips the sign-in step.
- Enroll now tells you when an account needs a password sign-in first.
- New endpoint: `POST /api/v1/auth/login`.

## 0.3.1 — stable release signing (install over the top)
- CI now builds a *signed release* APK with one stable key (stored as GitHub
  secrets), so future updates install over the existing app and keep enrollment.
- One-time transition: this build's package id is `com.kairos.app` (the debug
  builds were `com.kairos.app.debug`), so uninstall the current app and enroll
  once more. Every update after this installs cleanly on top.

## 0.3.0 — workouts (day-level)
- Workout prompts on Home now open an action sheet: Mark as done, Rest day, or
  undo. Backed by `POST /api/v1/workouts/complete` / `/uncomplete` / `/rest`.
- Set-by-set logging (exercises, weights, reps) is the next workout increment.

## 0.2.0 — home dashboard + tap-to-complete
- Home now shows the personal day from `GET /api/v1/dashboard`: an overall
  completion percent, per-category progress bars, an overdue section, and the
  day grouped by category (chores, reading, exercise, school, …).
- Tap a task to complete/uncomplete it (`POST /api/v1/tasks/{id}/complete` /
  `/uncomplete`); bars and percent refresh from the server so derived values
  stay authoritative.
- Pull to refresh; loading, error (with retry), and empty-day states.
- Workout prompts are shown but not yet tappable (they need the workout logger,
  a later increment).

## 0.1.0 — scaffold + enrollment/sign-in
- New native Kotlin / Jetpack Compose project (Material 3, single-activity).
- Configurable server base URL (no host baked into the repo); `/meta` handshake.
- Enrollment by one-time code: `/auth/enroll` -> device token -> `/me`.
- Device token stored encrypted via an AES-256-GCM key in the Android Keystore.
- Session-driven auth gate: Setup -> Enroll -> Home, with sign-out (`/auth/revoke`).
