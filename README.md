# Upkeep

A calm, offline-first Android app for home maintenance and warranties. Add something you own
in under 30 seconds, and Upkeep tells you what needs attention and proves what you own.

**Status: Phase 6 (unique features and release readiness) on branch
`arena/f6d865e7-maintainance`, in progress — Phase 5 is complete and open as its own PR.** Every receipt, warranty and manual now has somewhere to live:
attach it from the ML Kit document scanner, the photo picker or the file picker, let on-device
text recognition suggest the store, date and total, and find it again by typing any word printed
on it. The Timeline from Phase 3 still opens the app. Motion and monetisation follow in later
phases (see the roadmap at the bottom).
Nothing about how the app behaves changed in Phase 5: every transition below is an explanation
of a change that had already happened.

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
an import or lives in the same package. Libraries are AGP 8.7.3 / Kotlin 2.0.21 / Compose BOM
2024.12.01 plus Room, Hilt, WorkManager, Coil and (new in Phase 4) ML Kit text recognition and the
Play-services document scanner, and the APIs used were checked against current docs rather than
guessed. Unit tests were written for every pure model and none of them has been run either.

Phase 4 adds two libraries and a database migration on top of that, so the first build is the
one to watch: `text-recognition 16.0.0` (bundled Latin model) and
`play-services-mlkit-document-scanner 16.0.0-beta1`. Run `./gradlew :app:assembleDebug` and send
me the first error; I will fix it before Phase 5.

---

## What Phase 6 adds

Arriving one feature at a time, each committed separately so a build failure has one obvious
suspect.

### Break mode

The screen you open when something has just stopped working, reached from the item screen where
a worried person will look — directly under the warranty, labelled as the problem rather than as
a feature. It shows warranty status and days left, the serial number, the receipt thumbnails,
the last service and who to call, and one button that hands the lot to a message.

Nothing in it is a new record: it is a second view of rows the app already had, which is why it
cannot disagree with the item screen. Two writes exist, both as links — add a receipt, edit the
contact.

**Schema version 4** adds `items.technician_contact` (`MIGRATION_3_4`): nullable and additive, so
existing items keep working and simply show no contact. The field is free text, because "Ahmed,
0911 234 567" is a legitimate answer; `ContactTarget` decides what the app can do with it — dial
it (7+ digits), mail it (has an `@` and a domain) or copy it — and that decision is a unit test.

### Cost view

Reached from Settings → *Money → Costs*. Two lists, by year and by thing, and every amount on
them is per currency, because that is the only way they are added up: `CostLedger` keeps one
running total per currency code and never merges two, since an offline app has no exchange rate
to merge them with. A completion with no cost, or with no currency recorded, is counted in a
footnote rather than added as zero.

**This also fixed a real bug**: the item screen's "total spent" was `SUM(cost_minor)` over every
log regardless of currency — the exact addition the phase forbids. It now sums through the same
ledger and shows one line per currency.

### The optional app lock

Off by default. When it is on, `AppLockGate` wraps the shell — not any one screen — so there is
no route that can be deep-linked to or restored around it. It asks for any biometric, with the
device PIN as the fallback through `BiometricPrompt`'s allowed authenticators; Settings shows the
switch as unavailable when the device has no screen lock, rather than offering a switch that
cannot work.

Two decisions keep it from being a nuisance: the app starts locked when the setting is on, which
is the only way a cold start never flashes the library, and leaving the app relocks it only after
**30 seconds**, so answering a notification or rotating the phone does not turn a fingerprint into
a chore. Rotation is a configuration change and the timer lives in a ViewModel that outlives it,
which is why turning the phone does not ask again. Cancelling the prompt leaves the lock screen
up with a button — a refusal never falls through to the content.

`MainActivity` is a `FragmentActivity` for this one reason: `BiometricPrompt` needs a
FragmentManager to survive a configuration change mid-prompt. Compose does not mind which activity
it draws into.

### Backup and restore

One ZIP holds everything: rooms, things, tasks, service history, documents, and the images
themselves. `backup.json` plus a `media/` folder; both directions go through the system file
picker, so there is no storage permission and the app only ever touches the file the user chose.

Two properties are worth the code they cost:

- **Nothing is written until everything is verified.** The ZIP is read into memory and
  `BackupValidator` — pure and tested — checks the envelope name, the version (a newer file is
  refused rather than half-read), every media reference, every parent reference, the shape of
  every media key (no `..`, no absolute paths), and that every required date parses. Only then
  does a single row or file change, which is what "a damaged ZIP is rejected without touching
  existing data" means in practice.
- **A restore adds, it never removes.** Rooms are matched by name and reused; everything else is
  inserted under fresh ids with its relationships remapped. Reinstalling gives an empty library,
  so the result is exactly the backup; restoring on top of a full one gives a copy, which is
  recoverable, rather than a merge that deleted something.

Media is written before the row transaction, so a failure there leaves orphans for the existing
sweep to delete rather than rows pointing at files that never arrived. The search index needs no
special case: its triggers fire on insert like any other write.

The purchase is deliberately **not** in the backup. A ZIP is a data file that anyone can edit; a
licence is a fact about a Google account, and the unlock screen's Restore is how it comes back.

### The one-time unlock

One non-consumable Play Billing product (`upkeep_pro_unlock`) removes the free limit of 12 things.
No server, no subscription, no account of our own.

The rules the implementation exists to get right:

- **Pending is not purchased.** A purchase in `PENDING` (cash at a shop, a slow bank) writes a
  pending flag and grants nothing; Play's later callback is the only thing that unlocks.
- **Acknowledge or be refunded.** Play refunds anything unacknowledged after three days, so every
  `PURCHASED` purchase is acknowledged — including ones found by Restore.
- **Restore means ask Play.** The entitlement is cached in its own DataStore file so the unlocked
  app works offline and after a cold start; Restore queries the account again and can only grant,
  never revoke. A dropped connection changes nothing.
- **The limit is on creating, and only on creating.** Editing, completing, deleting, exporting and
  restoring are never gated, and a restore never counts against the limit — a limit that hides
  the user's own data would be a data-loss bug with a price tag.

The entitlement lives apart from user settings and apart from anything a backup ZIP carries: a
purchase is a fact about a Google account, not about the household.

### Home-screen widget

A Glance widget shows the next three things due: the row title, and a label that is the only
word the app is allowed to guess — *Today*, *Tomorrow*, *3 days late*, or the date. The choice of
those four buckets is `DueBands`, pure and tested, because a widget cannot call
`stringResource`; the widget only looks the chosen string up.

There is no cache and no second copy of the truth: the widget reads the same `tasks` table the
Timeline reads. It is refreshed after every task write (`saveTask`, `completeTask`, `snoozeTask`,
`deleteTask` and both undos), at app start, and by the daily reminder worker — the last one
matters even on a quiet day, because *Tomorrow* has to become *Today* without the app being
opened. The launcher's own half-hourly tick is the backstop.

Tapping the widget opens the app. There is deliberately no *Done* button on it: completing a
task writes a service log and may carry a cost, which is a decision for a screen that offers Undo.

### Handover report

Settings → *Reports → Handover report* builds a PDF for whoever takes over the home, using the
platform's own `PdfDocument` — no library, no web view, A4 at 72 dpi, three text styles and a
line wrapper. Five switches choose what goes in (serial numbers, recurring upkeep, spending,
document counts, technician contacts); the composer never invents a value, so an item with no
serial simply has no serial line rather than "unknown".

The split is deliberate: `HandoverComposer` decides every line and is pure JVM code with tests,
while `HandoverPdf` only decides where the lines break and when a page runs out. Money in the
report is formatted in the root locale, because a report written on one phone is read on another.

The PDF is written to `files/reports/` and shared through a `FileProvider` grant for that one
file; generating a new report deletes the previous one, so the folder cannot grow.

### Weekend batch

Reached from the Timeline's calendar action. Everything due in the next seven days — overdue
work included, because leaving it out produces a plan that ignores the thing that has been
waiting three weeks — grouped by the thing it belongs to, with **one combined parts list** and a
per-currency estimate. `BatchPlanner` is pure Kotlin and unit-tested for the window, the
grouping order and the case-insensitive de-duplication of parts ("XWF filter" and "xwf FILTER"
are one trip to the shop, not two). The list can be shared as text, built from the same plan the
screen draws.

## What Phase 5 adds

Motion, and nothing else. No feature is added, no query changes, no screen gains or loses a
button — the rules from Phase 4 (and the checks that protect them) still hold.

**Shared elements, wired once.** `SharedTransitionLayout` wraps the navigation graph and hands
each destination its two scopes through composition locals (`core/design/motion/SharedMotion.kt`),
so a screen asks for `Modifier.sharedItemPhoto("item-photo-$id")` or
`Modifier.sharedItemBounds("item-card-$id")` and nothing else knows motion exists. The item photo
flies from the home row into the detail hero; the card around it grows with it. Screens opened
outside the graph (previews) get the modifier back unchanged, so there is exactly one code path.

**The action button becomes a sheet.** One animated value drives the sheet's scale, its alpha and
the button's 45° turn, and the scale origin is the button's own corner, so it reads as one object
changing shape rather than three animations starting together. Because it is a spring towards a
target, tapping again mid-open reverses it from wherever it had reached.

**Completion is choreographed, not announced.** Tapping *Mark done* fires one haptic, the tick
draws itself along its own path (measured with `PathMeasure`, so it looks like a pen), and the
sheet closes 220 ms later. The row then animates to its new place (`Modifier.animateItem()`) so
the list closes its gap instead of jumping, and the health ring fills to the new share. The write
happens exactly once and is not delayed by any of it — with movement reduced the delay is zero.

**Detail hero parallax.** The hero is a fixed, clipped 220 dp frame with the photo 280 dp inside
it: the page moves, the frame does not, and the photo travels at most 28 dp inside 30 dp of
slack, so no edge can be revealed at any scroll position. Nothing is re-measured per frame, which
is what keeps a 500-item library scrolling at frame rate.

**The month strip compresses.** The first ~300 dp of scroll squeezes it towards its start corner
on a graphics layer — a scale, not a layout change — so the list gains room without a re-measure.

**Predictive back follows the finger.** `PredictiveBackHandler` drives the detail and viewer
screens: the screen shrinks to 94% and rounds its corners in proportion to the progress, and if
the gesture is abandoned the value settles back with a 160 ms tween instead of snapping. A
committed gesture leaves from wherever the finger was, so there is no jump to 1.0 first.

**Reduced motion is a first-class path, not a fallback.** `LocalReduceMotion` already reads the
system animator scale; every new animation consults it. With it on, shared elements stand down,
destinations cross-fade instead of sliding, the tick and the ring appear finished, the strip
stays still and predictive back returns 0 — the same information, no travel.

### Phase 5 acceptance checks

| Check | How it is met |
| --- | --- |
| Interrupting or reversing a transition causes no jump or blank frame | every animation is a spring or tween towards a target, so a reversal continues from the current value; the shared-element modifiers return a plain `Modifier` when the host is absent, so there is never a frame with nothing to draw |
| Scrolling stays smooth with 500 items | thumbnails are 512 px through Coil, rows animate placement only, the hero parallax and strip compression are graphics-layer transforms with no per-frame layout |
| TalkBack order and focus stay correct | no animation introduces or reorders focusables: the tick overlay and the FAB sheet are drawn inside existing containers, and the completion sheet keeps the form in place under the tick |

### Phase 5 dependency

`androidx.compose.animation:animation` is now an explicit dependency (it was already on the
classpath through `foundation`). No new permission, no schema change, nothing to migrate.

---

## What Phase 4 adds

**A document is a row plus two files.** The row is `documents` (schema version 3); the files are
a copy of the original and a thumbnail, both in app-private storage under `files/documents/` and
`files/thumbnails/`. Nothing points at a content URI that can expire, so a receipt attached today
still opens in five years.

**Three ways in, and none of them can leave a mess.** The ML Kit document scanner (camera, crop,
multi-page, `DocumentScanner.kt`), the Android photo picker (`PickVisualMedia`, no storage
permission) and the file picker (`OpenDocument`, images and PDFs). Every route ends in the same
`DocumentStore.copyFrom`, which reads the type, refuses anything outside
`image/jpeg|png|webp|heic|avif` and `application/pdf`, and stops at **40 MB** with a sentence the
user can act on. A cancelled scan returns no URI, so nothing is copied and nothing needs sweeping;
a document that is copied but never saved is deleted in `onCleared`, so backing out of the editor
leaves the disk exactly as it found it.

**Text recognition is a suggestion, never an edit.** `TextRecogniser` runs ML Kit's on-device
Latin recogniser (`DEFAULT_OPTIONS`) over the image, or over the first three pages of a PDF
rendered at 1600 px, and `ReceiptParser` turns the result into three guesses: the store, the date
and the total. Each guess has a **Use** button and its own line; nothing is written until the
user confirms it, and manual entry is always there for the scripts the recogniser does not read —
the editor says which ones it does. Arabic, Amharic, Chinese and every other non-Latin script are
typed by hand, and that is a supported path rather than a degraded one.

**The vault is a grid you can narrow** by type, by thing and by year — three chips, all
combinable, with the year taken from the document's own date and falling back to the year it was
added. Tap a card and the viewer opens full screen on black: pinch to zoom 1–6×, double-tap to
2.5×, PDF pages rendered one at a time so a 40-page manual never allocates 40 bitmaps.

**Search is Room FTS4, not a `LIKE` scan.** A hand-written `search_index` virtual table
(`SearchSchema.kt`, `SearchSql.kt`) is kept in step by SQL triggers on items, tasks and documents,
so notes, serial numbers and recognised text all become searchable the moment they are saved. The
query is tokenised in Kotlin (`SearchQuery`) — lowercase alphanumeric words, the last one a
prefix so search works while typing — which means FTS operators can never reach SQLite. An empty
index with records present is rebuilt at startup, and `docs/DATA-LIFECYCLE.md` documents the
sweep that deletes files no row refers to.

**A large PDF or photo does not freeze the app.** Decoding, copying, thumbnailing, page counting
and recognition all run on `Dispatchers.IO`; the grid loads 512 px thumbnails through Coil rather
than originals; the viewer renders one page at a time and recycles the previous bitmap.

### Phase 4 dependencies

| Library | Why | Cost |
| --- | --- | --- |
| `com.google.mlkit:text-recognition:16.0.0` | On-device OCR for receipts | Bundled Latin model, ~4 MB; no network, no Play services |
| `com.google.android.gms:play-services-mlkit-document-scanner:16.0.0-beta1` | Camera, edge detection, crop, multi-page | Play services module; absent on some devices, so the editor always offers the other two routes |

**No INTERNET permission, still.** The recogniser ships its model in the APK and the scanner is a
Play services module, so Phase 4 added no permission at all — the manifest comment says so
explicitly.

**Schema version 3** adds `documents` and `search_index` in `Migrations.kt` (`MIGRATION_2_3`),
which also backfills the index from existing items and tasks so search works on day one after an
upgrade.

---

## What Phase 3 adds

**The Timeline is the screen the app deserves to open on.** Everything due in the next 90 days,
in four groups whose names mean what they say (`core/model/timeline/TimelineGrouper.kt`):

| Group | Rule |
| --- | --- |
| **Overdue** | due before today |
| **This week** | today through the coming Sunday, inclusive |
| **This month** | after that Sunday, through the last day of the current month |
| **Later** | the rest of the 90 days |

Tasks past the window are dropped rather than piled into "Later", the headers are sticky, and
tasks inside a group are ordered by due date then title. The arithmetic is pure Kotlin with no
Android and no clock, so the awkward cases — a Sunday "today", the last day of a month, 29
February — are unit-tested instead of eyeballed.

**The month strip and the list cannot disagree.** The strip is derived from the same grouped
state: the highlighted chip is whatever month the first visible row belongs to, and tapping a
chip scrolls to that month's first task (or to the next task after it, if that month is empty).
Dots are a density glance — 1–2 tasks, 3–5, 6+ — and overdue work is deliberately not counted.
A device whose date moved backwards or forwards regroups on resume, because "today" is state in
the ViewModel rather than a `LocalDate.now()` buried in composition.

**Two ways to act, one result.** Every row swipes to complete (left to right) or to snooze
(right to left), and carries the same two buttons for anyone who does not swipe — including
TalkBack, where swipe gestures are not obvious. The swipe is the one-gesture path (done today,
nothing recorded); the tick opens the completion sheet, so the record-keeping version is one tap
away; the clock opens snooze. A swipe never leaves a hole: the row snaps back
and the list redraws from the database, so a task either moves group or leaves the list because
its data says so.

**Completion records what you are willing to type.** The sheet (`feature/completion/
CompletionSheet.kt`, shared by the Timeline and the item screen) takes a date, a cost, who did
it, a note and a photo — all optional. Two taps finishes a chore; a receipt-grade entry costs a
little more. The photo is a picker `Uri` until you confirm, then it is copied into app-private
storage by `PhotoStore`, so an abandoned sheet leaves no orphan.

**Snooze always moves forward** and never invents history: the target date is the later of the
option's offset from today and one day after the task's own due date, so snoozing an overdue
task cannot leave it in the past, and snoozing does not write a service log. Undo restores the
previous due date exactly.

**One notification a day, and it keeps working when the app does not.** A periodic
`ReminderWorker` runs at the time chosen in Settings, reads what is due with a single query and
posts **one** notification naming the most urgent task. Done and Snooze are notification
actions: they go to a `BroadcastReceiver`, which enqueues a `CoroutineWorker` — a broadcast has
seconds to live and the process may be dead, whereas WorkManager finishes the write even if the
app is killed or the phone reboots. Both `PendingIntent`s are immutable, the taps deep-link to
`upkeep://timeline`, and the worker reaches the graph through a Hilt `@EntryPoint` rather than a
second Hilt/WorkManager integration.

**Warranty alerts at 60 and 14 days** come from the same worker on a separate channel, so the
daily nudge can be muted without losing the warning. Each `(item, threshold)` is remembered in
DataStore (capped, oldest-trimmed) so a warranty is mentioned **once**, not once a day for two
months — a fact about notifications, not about the user's data, so it needs no migration.

**The health score** is the share of active tasks that are not overdue. With no tasks it is not
100% and not 0%: it shows what the number will mean instead of inventing one.

**Denying notifications changes nothing else.** `canPost()` guards every post, so a denial means
a quiet app rather than a failing job; the Timeline shows a banner and Settings has a row that
reopens the system dialog (or the system settings, once Android stops showing it), so the
permission can be granted later without hunting.

### Phase 3 dependency

**WorkManager 2.9.1 — the first dependency added since Phase 1.** A periodic job that survives
reboots needs an OS scheduler; `AlarmManager` plus a boot receiver would be more code, not less
code. It is used for exactly two workers: the daily nudge and the Do/Snooze write-behind.

**No schema change.** Every Phase 3 query reads columns Phase 2 already had, so the database
stays at version 2 and there is no migration to review. The grouping, the month strip and the
health score are computed in Kotlin from one flow of tasks, which is why they cannot drift apart.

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
Room 2.6.1, DataStore 1.1.1, WorkManager 2.9.1, Compose BOM 2024.12.01, Navigation 2.8.5, Coil
2.7.0. Phase 2 added no dependency (the photo picker came from `activity-compose` 1.9.3);
**Phase 3 adds WorkManager**, and nothing else.

| Dependency | Why |
| --- | --- |
| `kotlinx-serialization-json` | Type-safe Navigation Compose routes require it. |
| `material3-adaptive-navigation-suite` | `NavigationSuiteScaffold` lives here. |
| `material3.adaptive:adaptive` | Provider of `ExperimentalMaterial3AdaptiveApi`, pinned explicitly. |
| KSP (not kapt) | Room and Hilt compilers. |
| `androidx.test:runner`, `room-testing` | Device tests for the database. |

ML Kit and Play Billing are deliberately absent; each arrives with the phase that uses it. Coil 2 pulls OkHttp transitively, which is unused: every image comes from a `File`.

---

## Check Phase 3

**The Timeline**

- [ ] Install, add a few things, then set one task's due date to yesterday, one to today, one to
      the coming Sunday, one to the end of the month and one to next month: all five appear under
      the right headers, and the headers stay put while the list scrolls under them.
- [ ] Scroll: the highlighted month chip follows the list. Tap another month: the list scrolls
      there and the chip highlights.
- [ ] Set the device date forward a month and return to the app: the list regroups on resume, the
      "this month" bucket is now the new month, and today's tasks moved to Overdue.
- [ ] Set the date back: it regroups the other way. Nothing is lost.
- [ ] With no tasks at all, the Timeline is an empty state with *Add task*, and the health card
      says what the score will mean instead of showing 100%.

**Complete and snooze**

- [ ] Swipe a row left to right: it completes, a snackbar says when it is next due, and *Undo*
      puts it back with the old date.
- [ ] Swipe right to left: the snooze sheet opens with the three options and the date each one
      lands on. Pick one; the snackbar offers Undo.
- [ ] Snooze an overdue task: it lands in the future, never on the same day.
- [ ] Use the two buttons on a row instead of swiping: same results.
- [ ] Complete with a cost, who and a note: the item screen's history shows all three, and a
      photo attached to a completion is visible there too.
- [ ] TalkBack: each row's buttons are announced with the task's title.

**Notifications (the part that is easy to get wrong)**

- [ ] Keep a task due today, set the reminder time two minutes ahead in Settings, background the
      app: one notification arrives, naming the task.
- [ ] **Force-stop the app**, wait for the next day's reminder: it still arrives (WorkManager, not
      the process).
- [ ] From the notification, press **Done** with the app closed: reopen the app — the task is
      completed, rescheduled, and the history has the row.
- [ ] From the notification, press **Snooze** with the app closed: the task moves to tomorrow.
- [ ] Tap the notification body: the app opens on the Timeline, whatever screen was showing.
- [ ] Only one reminder can exist: trigger the job twice and confirm the second replaces the
      first instead of stacking.
- [ ] Turn reminders off in Settings: the notification goes away and no new one appears. Turn it
      back on at a new time: it follows the new time.

**Warranties**

- [ ] Set an item's warranty to end in 60 days: one alert. The next day, no repeat.
- [ ] Set another to end in 14 days: its own alert, on the warranty channel.
- [ ] Mute the reminders channel in system settings: warranty alerts still arrive on their own
      channel.

**Denying notifications**

- [ ] Fresh install, deny the permission: the app is fully usable, the Timeline shows a banner
      (*Turn on* or *Settings*), and Settings shows *Off* with the same route back.
- [ ] Grant it later from Settings: reminders arrive without a reinstall.

**Tests**

- [ ] `./gradlew :app:testDebugUnitTest` — the grouping rules (Sunday boundaries, month end, leap
      day, the 90-day window, sorting, empty sections), the month strip's counts, the health
      score (including "no tasks" and "everything overdue"), snooze never moving backwards, and
      the reminder delay across midnight, at the exact time, and with a clamped hour.

---

## Check Phase 2 (still true)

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
| 2 | Items, rooms, tasks and recurrence: editors, recurrence engine with tests, room management, completed item screen |
| 3 | Timeline: month strip, grouping, swipe to complete/snooze, daily WorkManager reminders, deep links |
| 4 | Documents, ML Kit scanning + on-device OCR, vault grid with filters, global search, orphan-file sweep ← this branch |
| 5 | Motion: shared-element item hero, container transforms, completion choreography, parallax headers, predictive back ← this branch |
| 6 | Break mode, weekend batch, cost view, PDF handover, Glance widget, Play Billing unlock, ZIP backup/restore, biometric lock ← this branch |
