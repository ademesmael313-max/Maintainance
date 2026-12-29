# Upkeep

A calm, offline-first Android app for home maintenance and warranties. Add something you own
in under 30 seconds, and Upkeep tells you what needs attention and proves what you own.

**Status: Phase 2 (items, rooms, tasks and recurrence) on branch
`arena/e68c0e64-maintainance`.** You can now create real things, real rooms and real recurring
tasks, and complete a task with Undo. Timeline grouping, scanning and monetisation follow in
later phases (see the roadmap at the bottom).

---

## Build and run

Requirements: Android Studio (Ladybug or newer), JDK 17, Android SDK 35.

```bash
./gradlew :app:assembleDebug          # build
./gradlew :app:installDebug           # install on a device / emulator (minSdk 26)
./gradlew :app:testDebugUnitTest      # JVM tests
./gradlew :app:connectedDebugAndroidTest  # device tests
```

The Gradle wrapper jar is a binary and is not committed, so the first sync needs one of:

* **Android Studio** — *File ▸ Open* the repository root and accept the prompt to use the
  Gradle wrapper (Studio writes `gradle/wrapper/gradle-wrapper.jar`); or
* **A local Gradle install** — `gradle wrapper --gradle-version 8.11.1`.

### Honest note on verification

This was written in a sandbox with **no JDK, no Android SDK and no access to Google Maven**, so
**nothing has been compiled or run**. Machine-checked instead: every XML and TOML file parses,
every `R.string` / `R.plurals` / `@drawable` / `@style` reference resolves, no duplicate
resources, every Kotlin package matches its folder, every project-internal import resolves to a
real declaration, every file's brackets balance, and every unresolved-looking symbol either has
an import or lives in the same package. Libraries stay on the phase-1 set (AGP 8.7.3 / Kotlin
2.0.21 / Compose BOM 2024.12.01) and the APIs used were checked against current docs.

Run `./gradlew :app:assembleDebug` and send me the first error; I will fix it before Phase 3.

---

## What Phase 2 adds

**A real recurrence engine** — `core/model/recurrence/RecurrenceCalculator.kt` is pure Kotlin:
no Android, no clock, no database. Every date is passed in, which is what makes the awkward
cases testable.

* *Completion-based* schedules roll from the day you actually finished, so a late task simply
  resets the rhythm.
* *Fixed* schedules are pinned to an anchor date and always land on the next calendar
  occurrence, whether you finish early or late.
* Because fixed occurrences are computed from the anchor rather than from the previous one,
  clamping never accumulates: 31 January + 1 month is 28 February, and the *next* one is
  31 March, not 28 March.
* Very late completions jump straight to the right occurrence by estimating the step count
  first, so a series untouched for years is found in a couple of steps, not a hundred.

**Completing a task is one transaction** — the service log row and the new due date are written
together in `TaskRepository.completeTask`, so a crash can never record "done" without
rescheduling or reschedule without recording. **Undo** reverses both in a second transaction.
The app-wide snackbar, hosted by the shell above the navigation suite, carries the Undo action
and says when the task is next due.

**Onboarding with suggestions you can edit** — pick what you own, then review the reminder
Upkeep proposes for each thing: change the title and the interval before anything is written.
The copy says plainly that intervals are a starting point and to check the manufacturer's
manual for your model. Nothing touches the database until the last button is pressed.

**Rooms that behave** — add, rename, reorder (move up / move down) and delete from the Home
room cards. Reordering rewrites the whole order in one transaction. Names are trimmed and
duplicates are refused with a message that stays inside the dialog. Deleting a room never
deletes its items.

**Two editors** —
* Item: name, category, room, brand, model, serial, purchase date, price, warranty end, notes
  and a photo picked with the Android photo picker (no storage permission, copied into
  app-private storage, only the path in the database).
* Task: title, item, interval (days / weeks / months / years), next due date, fixed-schedule
  switch, reminder lead time, estimated cost and part size.

Only the name is required in both. Money is parsed from what people actually type —
`1 250.50`, `1.250,50`, `1250` — into minor units, and rejected with a sentence when it is not
an amount. A warranty end before the purchase date is refused. Leaving a dirty form asks before
discarding, from the top bar and from system back alike.

**A complete item screen** — photo, identity, room, price, a warranty card that counts down
(days left, ends today, ended on a date), the tasks attached to the item with their due state
(overdue in red with an alert icon), the service history with cost and who did it, and total
spent across every logged completion.

**Schema version 2** — `tasks.anchor_date` (nullable) pins fixed schedules. It ships with an
explicit `MIGRATION_1_2`; there is no destructive fallback anywhere, because a missing
migration is a bug to fix rather than data to drop. Room now exports its schema on every real
build, so future migrations can be tested against snapshots.

### Packages

```
app/src/main/kotlin/com/upkeep/app/
├── UpkeepApplication.kt        @HiltAndroidApp
├── MainActivity.kt             edge-to-edge; theme + onboarding gate
├── UpkeepApp.kt                shell: navigation suite, action button, snackbar host
├── AppViewModel.kt             theme / onboarding state
├── navigation/                 type-safe routes, destinations, NavHost
├── core/
│   ├── common/                 formatting: dates, money parsing and formatting, currency
│   ├── data/                   ItemRepository, RoomRepository, TaskRepository, PhotoStore,
│   │                           SettingsRepository, entity → schedule mapping
│   ├── database/               Room: entities, DAOs, converters, migrations, Hilt module
│   ├── design/                 theme tokens, icons, form fields, dialogs, states
│   └── model/                  Money, Interval, recurrence calculator, category enums
└── feature/
    ├── timeline/  home/  vault/     the three destinations (Home is fully interactive)
    ├── item/                      item detail + item editor
    ├── task/                      task editor
    ├── settings/                  theme, dynamic colour, currency, reminder time
    ├── onboarding/                pick appliances, review and edit the suggestions
    └── placeholder/               the one quick action still waiting: the scanner
```

**Design system** (`core/design`) — dynamic colour on Android 12+ with a warm clay/sage/lagoon
fallback palette, one type scale with tabular figures, one spacing scale, motion tokens that
respect "Remove animations", a hand-drawn vector icon set (now including tick, calendar,
pencil, bin, chevrons and shield), and shared form controls: text field, date field, interval
input, section card, confirm dialog, discard dialog, date picker, save bar.

**Room** — `rooms`, `items`, `tasks`, `service_logs`, `documents` with indices, foreign keys and
exported schemas. Dates are `LocalDate` (stored as epoch day); money is minor units + ISO
currency code, never a `Double`.

**Coil** — loads photos from app-private files only. There is no network model anywhere, and
the app has **no INTERNET permission**.

### Deletion rules (decision + rationale)

Full write-up: **[docs/DATA-LIFECYCLE.md](docs/DATA-LIFECYCLE.md)**. Short version:

| Delete | Effect |
| --- | --- |
| **Room** | Items survive: `items.room_id` is `SET NULL` and they become unassigned. A label must never delete records. |
| **Item** | Cascades to its tasks, its service logs and its documents. A task or receipt without its appliance is meaningless, and orphaned spend would corrupt the cost view. The confirmation says so before it happens. |
| **Task** | Cascades to its service logs (history cannot be attributed without the schedule). |
| **Files** | Never touched by SQLite. The repository gathers file paths in the same transaction, deletes files best-effort after commit (a failed unlink must not roll back a user's delete), and a phase-4 orphan sweep cleans up anything left by a crash — including a photo copied in and then abandoned with the form. Nothing outside app-private storage is ever touched. |

### Versions and dependencies

Pinned in `gradle/libs.versions.toml`: AGP 8.7.3, Kotlin 2.0.21, KSP 2.0.21-1.0.28, Hilt 2.52,
Room 2.6.1, DataStore 1.1.1, Compose BOM 2024.12.01, Navigation 2.8.5, Coil 2.7.0. **Phase 2
added no dependency**: the photo picker comes from `activity-compose` (1.9.3), which was already
in the build.

| Dependency | Why |
| --- | --- |
| `kotlinx-serialization-json` | Type-safe Navigation Compose routes require it. |
| `material3-adaptive-navigation-suite` | `NavigationSuiteScaffold` lives here. |
| `material3.adaptive:adaptive` | Provider of `ExperimentalMaterial3AdaptiveApi`, pinned explicitly. |
| KSP (not kapt) | Room and Hilt compilers. |
| `androidx.test:runner`, `room-testing` | Device tests for the database. |

WorkManager, ML Kit and Play Billing are deliberately absent; each arrives with the phase that
uses it. Coil 2 pulls OkHttp transitively, which is unused: every image comes from a `File`.

---

## Check this phase

**The 30-second test**

- [ ] Cold start from a fresh install: *Skip* onboarding, Home, *Add item*, type a name, save.
- [ ] On the item screen, *Add a task*, type a title, save. Both writes take a few taps, not a
      form to fill in.

**Onboarding**

- [ ] Pick three things, press *Continue*: the review step lists three reminders.
- [ ] Tap a row, change the interval to 6 weeks, save: the row and the card copy update.
- [ ] *Add 3 things*: Home shows the rooms and things, each item already has its task.
- [ ] Re-read the suggestion copy: it says the interval is a starting point and to check the manual.

**Rooms**

- [ ] Add a room, rename it, move it up and down, delete it: items in it stay in Upkeep and show
      "No room".
- [ ] Try adding a room with a name that already exists, and one that is only spaces: the dialog
      stays open, says why, and keeps what you typed.

**Editors**

- [ ] Add an item with just a name: it saves. Add one with a price of `1 250.50`: it shows as
      `1,250.50` in the item's currency. Type `12x`: refused with a sentence.
- [ ] Pick a warranty date earlier than the purchase date: refused, with the reason.
- [ ] Type in a field, then press back: *Discard your changes?* appears. Cancel keeps the text.
- [ ] Add a photo, save, reopen: the photo is there. Open the photo picker and note there is no
      storage permission prompt.
- [ ] Edit a task, flip *Fixed schedule*, then complete it early: the next due date stays on the
      calendar day.

**Complete and undo**

- [ ] Tap the tick on a task: it is marked done, the due date moves, the history gains a row and
      a snackbar says when it is next due.
- [ ] Press *Undo*: the history row disappears and the old due date is back.
- [ ] Close the app mid-snackbar and reopen: the completion is still there (it was committed).
- [ ] Complete a task with a cost: *Total spent* on the item updates.
- [ ] Delete an item: its tasks and history go, and back lands on Home.

**Data survival**

- [ ] Add an item, force-stop the app from system settings, reopen: it is there.
- [ ] Rotate on every screen, including both editors: no crash, no lost text.

**Readability and access**

- [ ] Light, dark and system-following themes all readable, including status bar icons.
- [ ] Largest display font: no clipped labels, chips scroll instead of truncating.
- [ ] Turn on "Remove animations": the action button fades instead of scaling.
- [ ] TalkBack: the overflow menus, date buttons, chips and the tick on a task row are all
      announced, and every touch target is at least 48 dp.

**Tests**

- [ ] `./gradlew :app:testDebugUnitTest` — 31 January + 1 month (28 February and 29 February),
      29 February + 1 year, very late completion on both schedule kinds, fixed series not
      drifting after a short month, a decade-old weekly series resolved immediately, plus the
      phase-1 converters, money and interval tests.
- [ ] `./gradlew :app:connectedDebugAndroidTest` — completion writes the log and moves the due
      date, Undo reverses both (and twice is harmless), total spent sums every log, completing a
      missing task changes nothing, room delete detaches items, item delete cascades.

---

## Roadmap

| Phase | Scope |
| --- | --- |
| 1 | Foundation: packages, design system, navigation shell, database, placeholders |
| 2 | Items, rooms, tasks and recurrence: editors, recurrence engine with tests, room management, completed item screen ← this branch |
| 3 | Timeline: month strip, grouping, swipe to complete/snooze, daily WorkManager reminders, deep links |
| 4 | Documents, ML Kit scanning + on-device OCR, vault grid with filters, global search, orphan-file sweep |
| 5 | Motion: shared-element item hero, container transforms, completion choreography, parallax headers, predictive back |
| 6 | Break mode, home health score, warranty radar, weekend batch, cost view, PDF handover, Glance widget, Play Billing unlock, biometric lock, ZIP backup/restore, tested migrations |
