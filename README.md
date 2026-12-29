# Upkeep

A calm, offline-first Android app for home maintenance and warranties. Add something you own
in under 30 seconds, and Upkeep tells you what needs attention and proves what you own.

**Current status: Phase 1 of 6 is complete** — project setup, design system, navigation shell
and database. Phases 2–6 build on this and are listed at the bottom.

---

## Build and run

Requirements: Android Studio (Ladybug or newer), JDK 17, Android SDK 35.

```bash
# from the repository root
./gradlew :app:assembleDebug     # build
./gradlew :app:installDebug      # install on a connected device / emulator
./gradlew :app:testDebugUnitTest # JVM tests
./gradlew :app:connectedDebugAndroidTest # device tests
```

The Gradle wrapper jar is a binary and is not committed here, so the first sync needs one of:

* **Android Studio** — *File ▸ Open* the repository root, then accept the prompt to use the
  Gradle wrapper (or *File ▸ Sync Project with Gradle Files*). Studio writes
  `gradle/wrapper/gradle-wrapper.jar` for you; or
* **A local Gradle install** — `gradle wrapper --gradle-version 8.11.1`.

Then run the `app` configuration on an emulator or device (minSdk 26 / Android 8.0).

### What you will see

1. **Onboarding** — "What do you own?". Pick a few appliances and press *Continue* (or *Skip
   for now*). Each pick creates the item and its room, so the Home screen immediately has real
   content. Onboarding is a gate: it is stored in DataStore, so rotation and process death
   cannot re-run it.
2. **Timeline / Home / Vault** — the adaptive navigation shell. Bottom bar on a phone; a rail
   on a tablet or unfolded foldable (move the app to a large-window emulator to see it).
3. **Home** — rooms as cards with live item counts, read from Room through Flow.
4. **The action button** — expands into *Scan receipt*, *Add item*, *Add task*. Those three
   actions (and the empty-state buttons) currently show an honest snackbar naming the phase
   they land in, rather than pretending to work.
5. **Settings** (the sliders icon in every top bar) — theme (system / light / dark), dynamic
   colour, currency and daily reminder time. All of it persists in DataStore and the whole app
   re-themes immediately, in light and dark.

Make sure it works: rotate on every screen, kill the app and reopen (state sticks), turn on
"Remove animations" in accessibility settings (motion becomes fades), and run at a large font
size.

---

## Honest note on verification

This phase was written in a sandbox with **no JDK, no Android SDK and no access to Google
Maven**, so *nothing here has been compiled or run*. What *was* machine-checked: every XML and
TOML file parses, every `R.string` / `R.plurals` / `@drawable` / `@style` reference resolves to
a real resource, no unused resources remain, every Kotlin file's package matches its folder,
and every file's brackets balance. Version numbers are pinned to a mutually compatible set
(see `gradle/libs.versions.toml`) and the APIs used were checked against current docs.

Expect possible small fixes on first sync. Run `./gradlew :app:assembleDebug` and send me the
first error if anything fails; I will fix it before starting phase 2.

---

## Architecture

Single activity, MVVM with unidirectional data flow, Hilt, Room, DataStore, type-safe
Navigation Compose.

```
app/src/main/kotlin/com/upkeep/app/
├── UpkeepApplication.kt              @HiltAndroidApp
├── MainActivity.kt                   edge-to-edge, theme + onboarding gate
├── core/util/Formatting.kt           locale-aware time and currency labels
├── data/
│   ├── local/
│   │   ├── UpkeepDatabase.kt         version 1, schemas exported to app/schemas
│   │   ├── Converters.kt             LocalDate ⇄ epoch day, enums by name
│   │   ├── entity/                   RoomEntity, ItemEntity, TaskEntity,
│   │   │                             ServiceLogEntity, DocumentEntity
│   │   ├── dao/                      one DAO per entity, Flow based
│   │   └── model/RoomWithItemCount.kt
│   ├── repository/                   RoomRepository, ItemRepository
│   └── settings/                     UserSettings + SettingsRepository (DataStore)
├── di/DatabaseModule.kt              database + DAO providers
├── feature/
│   ├── onboarding/                   template list, screen, view model
│   ├── timeline/                     empty state (phase 3 fills it)
│   ├── home/                         room grid + counts
│   ├── vault/                        empty state (phase 4 fills it)
│   └── settings/                     view model, screen, dialogs
└── ui/
    ├── UpkeepApp.kt                  navigation suite + snackbar + action button
    ├── AppViewModel.kt               theme and onboarding gate state
    ├── navigation/                   type-safe routes, destinations, NavHost
    ├── component/                    top bar + scaffold, empty state, loading state,
    │                                 expanding action button, snackbar queue
    ├── icon/UpkeepIcons.kt           hand-drawn vector icons (no icon dependency)
    └── theme/                        colour, type, shape, spacing, motion, theme
```

### Decisions worth knowing

* **`RoomEntity`, not `Room`.** The data model's *Room* would collide with
  `androidx.room.Room`; the table is still called `rooms` and the domain word is still "room".
* **Dates are `LocalDate`**, stored as epoch day, so they are timezone independent. **Money is
  minor units + ISO currency code** on both items and tasks, never a `Double`.
* **`app/schemas/`** holds the exported Room schema. Every version bump adds a snapshot and a
  migration test.
* **Foreign keys are enforced**: deleting a room detaches its items (`SET NULL`), deleting an
  item cascades to its tasks, logs and documents.
* **No INTERNET permission.** The app is offline first; phase 4 (scanner model download) and
  phase 6 (Play Billing) are the only things that will ever need it.
* **Motion respects accessibility.** `LocalReduceMotion` observes the system animator duration
  scale live, so "Remove animations" swaps movement for fades.
* **Urgency is never colour alone** — icons and labels come with the timeline in phase 3.
* All user-facing text lives in `res/values/strings.xml`.

### Dependencies added beyond the brief

The brief named Kotlin/Compose/Material 3/Hilt/Room/DataStore/WorkManager/Navigation.
Phase 1 also resolves these, all strictly required by the named pieces — say the word if you
would rather avoid any of them:

| Dependency | Why |
| --- | --- |
| `kotlinx-serialization-json` | Type-safe Navigation Compose routes need it. |
| `androidx.compose.material3:material3-adaptive-navigation-suite` | `NavigationSuiteScaffold` lives here. |
| `androidx.compose.material3.adaptive:adaptive` | Transitive provider of `ExperimentalMaterial3AdaptiveApi`, pinned explicitly. |
| KSP (not kapt) | Room and Hilt compilers; faster and the current default. |
| `androidx.test:runner`, `androidx.room:room-testing` | Device tests for the database. |

WorkManager, ML Kit, Billing and Glance are deliberately **not** added yet; each arrives with
the phase that uses it.

---

## Testing this phase

**JVM** (`./gradlew :app:testDebugUnitTest`): `ConvertersTest` covers leap-day round trips,
timezone independence, null handling and unknown-enum fallbacks.

**Device** (`./gradlew :app:connectedDebugAndroidTest`): `UpkeepDatabaseTest` covers the room
item-count projection, `SET NULL` on room delete, `CASCADE` on item delete, and date-ordered
due-task queries in real SQLite.

**Manual checklist**

- [ ] First launch shows onboarding; *Skip* leads to an empty Timeline.
- [ ] Picking the fridge and the smoke alarm creates Kitchen + Hallway, and Home shows the
      counts; Timeline and Vault show their empty states.
- [ ] Settings: switching to Dark re-themes everything including the status bar icons.
- [ ] Settings: currency and reminder time survive a force-stop and cold start.
- [ ] Rotate on Home and Settings; the action button closes, dialogs keep their draft values.
- [ ] Tablet emulator: the bottom bar becomes a rail and content is not clipped.
- [ ] TalkBack: every control is announced; touch targets are at least 48 dp.

---

## Roadmap

| Phase | Scope |
| --- | --- |
| 1 ✅ | Project, theme, navigation shell, database, settings, onboarding |
| 2 | Items, rooms, tasks, the editor, recurrence engine (`LocalDate` month-end and leap-year rules) with unit tests |
| 3 | Timeline (month strip, grouping, swipe to complete/snooze, undo), completion → ServiceLog + next due date, daily WorkManager reminders with grouped notifications and Done/Snooze, deep links, boot persistence |
| 4 | Documents, ML Kit document scanning + on-device OCR, vault grid with filters, global search |
| 5 | Motion: shared-element item detail, container transforms, task-completion choreography, parallax headers, predictive back, scan-to-vault |
| 6 | Break mode, home health score, warranty radar, weekend batch, cost view, PDF handover report, Glance widget, Play Billing unlock, biometric lock, ZIP backup/restore |
