# Upkeep

A calm, offline-first Android app for home maintenance and warranties. Add something you own
in under 30 seconds, and Upkeep tells you what needs attention and proves what you own.

**Status: Phase 1 (foundation) on branch `arena/26703703-maintainance`.** Foundation only —
no feature logic. Items, tasks, recurrence, scanning, motion polish and monetisation follow in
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
every `R.string` / `R.plurals` / `@drawable` / `@style` reference resolves, no unused
resources, every Kotlin package matches its folder, every project-internal import resolves to
a real declaration, no duplicate declarations, and every file's brackets balance. Libraries
are pinned to a known-compatible set (AGP 8.7.3 / Kotlin 2.0.21 / Compose BOM 2024.12.01) and
the APIs used were checked against current docs.

Run `./gradlew :app:assembleDebug` and send me the first error; I will fix it before Phase 2.

---

## What Phase 1 contains

**Build** — Gradle with a version catalog, Kotlin 2.0.21, Compose, Material 3, Hilt, Room via
KSP, DataStore, Navigation Compose (type-safe routes) and Coil.

**Packages**

```
app/src/main/kotlin/com/upkeep/app/
├── UpkeepApplication.kt        @HiltAndroidApp
├── MainActivity.kt             edge-to-edge; theme + onboarding gate
├── UpkeepApp.kt                shell: navigation suite, action button
├── AppViewModel.kt             theme / onboarding state
├── navigation/                 type-safe routes, destinations, NavHost
├── core/
│   ├── common/                 formatting helpers (time, currency labels)
│   ├── data/                   repositories + SettingsRepository (DataStore)
│   ├── database/               Room: entities, DAOs, converters, database, Hilt module
│   ├── design/                 theme tokens, icons, reusable components
│   └── model/                  Money, Interval, category enums, RoomWithItemCount
└── feature/
    ├── timeline/  home/  vault/     the three destinations
    ├── item/                      item detail (photo + identity; rest in phase 2)
    ├── settings/                  theme, dynamic colour, currency, reminder time
    ├── onboarding/                pick your appliances; creates real items and rooms
    └── placeholder/               one screen backing the three quick actions
```

**Design system** (`core/design`)

* Dynamic colour on Android 12+, warm clay/sage/lagoon fallback palette, full light and dark
  schemes.
* Type scale with tabular figures for numbers, one spacing scale, soft shape tokens.
* **Motion tokens** (`UpkeepMotion`): durations of 200 / 300 / 400 ms, a responsive spring for
  finger-driven motion, a calm spring for arriving content, and ready-made enter/exit
  transitions. `LocalReduceMotion` watches the system animator duration scale live, so
  "Remove animations" swaps every movement for a fade.
* Hand-drawn vector icon set — no icon library dependency.
* Reusable **empty**, **loading** and **error** states, plus a photo component.

**Room** — all five entities with indices, foreign keys and schemas exported to `app/schemas/`:
`rooms`, `items`, `tasks`, `service_logs`, `documents`. Dates are `LocalDate` (stored as epoch
day); money is minor units + ISO currency code, never a `Double`.

**Navigation** — `NavigationSuiteScaffold` with Timeline / Home / Vault (bottom bar on phones,
rail on large windows), Settings in every top bar, type-safe routes including an argument-carrying
`ItemDetailRoute(itemId)` and `PlaceholderRoute(kind)`.

**The central action button** — expands into *Scan receipt*, *Add item* and *Add task*; each
navigates to a real destination (`PlaceholderScreen`) that names the phase which fills it in.
Back returns to the tab you left, and the button hides on pushed screens.

**Home** — rooms as cards with live item counts, and a *Your things* list (photo, name,
brand/model) that opens the item screen. Both read Room through Flow; the screen has real
loading, empty and error branches (error offers a retry).

**Coil** — loads photos from app-private files only. There is no network model anywhere, and
the app has **no INTERNET permission**.

### Deletion rules (decision + rationale)

Full write-up: **[docs/DATA-LIFECYCLE.md](docs/DATA-LIFECYCLE.md)**. Short version:

| Delete | Effect |
| --- | --- |
| **Room** | Items survive: `items.room_id` is `SET NULL` and they become unassigned. A label must never delete records. |
| **Item** | Cascades to its tasks, its service logs and its documents. A task or receipt without its appliance is meaningless, and orphaned spend would corrupt the cost view. Cost history *is* lost, so the delete confirmation must say so. |
| **Task** | Cascades to its service logs (history cannot be attributed without the schedule). Retiring a task via a future `archived` flag is the alternative to deleting it. |
| **Files** | Never touched by SQLite. The repository gathers file paths in the same transaction, deletes files best-effort after commit (a failed unlink must not roll back a user's delete), and a phase-4 orphan sweep cleans up anything left by a crash. Nothing outside app-private storage is ever touched. |

### Versions and dependencies

Pinned in `gradle/libs.versions.toml`: AGP 8.7.3, Kotlin 2.0.21, KSP 2.0.21-1.0.28, Hilt 2.52,
Room 2.6.1, DataStore 1.1.1, Compose BOM 2024.12.01, Navigation 2.8.5, Coil 2.7.0.

Beyond the libraries named in the brief, this resolves:

| Dependency | Why |
| --- | --- |
| `kotlinx-serialization-json` | Type-safe Navigation Compose routes require it. |
| `material3-adaptive-navigation-suite` | `NavigationSuiteScaffold` lives here. |
| `material3.adaptive:adaptive` | Provider of `ExperimentalMaterial3AdaptiveApi`, pinned explicitly. |
| KSP (not kapt) | Room and Hilt compilers. |
| `androidx.test:runner`, `room-testing` | Device tests for the database. |

WorkManager, ML Kit and Play Billing are deliberately absent; each arrives with the phase that
uses it. Coil 2 pulls OkHttp transitively, which is unused: every image comes from a `File`.
Swap to Coil 3 for a lighter dependency tree if that matters.

---

## Check this phase

**Launches and navigation**

- [ ] First launch shows onboarding; *Skip* lands on an empty Timeline.
- [ ] Picking appliances creates rooms and items; Home shows room cards and *Your things*.
- [ ] Timeline, Home, Vault all open; Settings opens from every top bar.
- [ ] The action button opens *Scan receipt*, *Add item* and *Add task* placeholders; system
      back (and predictive back) returns to the tab you came from, one step at a time.
- [ ] Tapping a thing in Home opens the item screen with its photo, details and price; back
      returns to Home.

**State**

- [ ] Scroll Home, switch to Vault, come back — scroll position is kept.
- [ ] Fill the Settings dialogs, cancel, reopen — no stale values.
- [ ] Rotate on every destination and on a placeholder: no crash, no lost scroll, action button
      collapses, onboarding does not re-run.

**Readability**

- [ ] Light, dark and system-following themes all readable, including status bar icons.
- [ ] Set display font size to the largest value: no clipped labels, buttons grow instead of
      cutting text, the settings rows wrap.
- [ ] Turn on "Remove animations": the action button fades instead of scaling.
- [ ] TalkBack: every control is announced, touch targets are at least 48 dp, icons without text
      have content descriptions.

**Tests**

- [ ] `./gradlew :app:testDebugUnitTest` — converters (leap day, timezone independence, nulls,
      unknown enums), money formatting (fraction digits, unknown currency), interval validation.
- [ ] `./gradlew :app:connectedDebugAndroidTest` — room/item projection, `SET NULL` on room
      delete, `CASCADE` on item delete, date-ordered due queries.

---

## Roadmap

| Phase | Scope |
| --- | --- |
| 1 | Foundation: packages, design system, navigation shell, database, placeholders ← this branch |
| 2 | Items, rooms and tasks: editors with smart defaults, recurrence engine (month ends, leap years, fixed vs. from-completion) with tests; item detail completed |
| 3 | Timeline: month strip, grouping, swipe to complete/snooze, completion writes a ServiceLog and reschedules, daily WorkManager reminders, deep links |
| 4 | Documents, ML Kit scanning + on-device OCR, vault grid with filters, global search, orphan-file sweep |
| 5 | Motion: shared-element item hero, container transforms, completion choreography, parallax headers, predictive back |
| 6 | Break mode, home health score, warranty radar, weekend batch, cost view, PDF handover, Glance widget, Play Billing unlock, biometric lock, ZIP backup/restore |
