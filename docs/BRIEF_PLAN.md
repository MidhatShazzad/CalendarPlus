FULL PLAN:

# CalendarPlus — Architecture and Implementation Plan

Status: **draft for developer approval** (Step 3 of the master brief)
Prepared: 7 Dec 2026. Version numbers below were checked against official release pages on that date; anything marked **TO VERIFY** was not confirmed and gets a spike (a short throwaway experiment) before we depend on it.

---

## 1. Decisions already made

| Item | Decision |
|---|---|
| App name | CalendarPlus (working name) |
| License | MIT |
| Test device | Redmi Note 11S, Android 13 |
| Scope | Claude's judgment, delivered in tiers (section 11) |
| Google import | Not early, but required in the finished product |

## 2. Decisions needing your approval

1. **Single Gradle module** (package-by-feature) instead of the multi-module layout in the brief. Reason: faster builds on a new PC, far less Gradle configuration, easy to split later.
2. **Roadmap reorder:** widgets and the daily agenda notification move ahead of academic/work schedules, because the brief calls them the highest-priority module.
3. **Store recurrence as an RFC 5545 `RRULE` string** rather than custom frequency/interval/weekday columns. Google and ICS both use RRULE, so import and export become near-direct mappings.
4. **Package ID.** Proposal: `io.github.<your-github-username>.calendarplus`. Needs your GitHub username.
5. **Dependency injection:** Hilt as in the brief, subject to a Phase 0 compatibility spike (see risks). Fallback: plain constructor injection with a small hand-written container.

## 3. Verified toolchain and versions

| Component | Version / status | Notes |
|---|---|---|
| Android Studio | Latest stable (the "Quail" line on Google's release page) | Install from developer.android.com/studio. Bundles the JDK, SDK manager and emulator |
| Android Gradle Plugin | 9.3.0 stable | AGP 9 needs Gradle 9.1.0+, JDK 17, and has **built-in Kotlin** (Kotlin Gradle plugin 2.2.10+). The old `org.jetbrains.kotlin.android` plugin must not be applied |
| Compose BOM | 2026.08.00 (Compose 1.12) | Compose 1.12 uses compileSdk 37 and needs AGP 9.1.1 or newer |
| Room | **3.0.1** (29 Jul 2026), package `androidx.room3` | New major version: Kotlin-only code generation via KSP, all DAO functions are `suspend` or return `Flow`, new Gradle plugin `androidx.room3`. Room 2.x is in maintenance mode, so we start on Room 3. Most online tutorials still show Room 2 and will not match |
| Glance (widgets) | 1.2.0 stable (26 Aug 2026) | Use 1.2.0. The 1.3.0 line is alpha and needs AGP 9.2.0+ |
| WorkManager | 2.12.0 (23 Sep 2026) | minSdk 24, so fine for API 29 |
| Google authorization | `play-services-auth` (docs show 22.0.0, **TO VERIFY** latest) | Use Credential Manager for sign-in and `AuthorizationClient` for API scopes |
| Drive backup scope | `drive.appdata`, classed non-sensitive | Per Google's Drive scope table |
| Date/time | `java.time` | Built in from API 26, so no desugaring needed at minSdk 29 |
| Hilt, KSP, Navigation | **TO VERIFY** | Must match AGP 9 / Kotlin. Resolved in the Phase 0 spike |
| RRULE expansion library | **TO VERIFY** | See section 6 |
| ICS parsing library | **TO VERIFY** | See section 6 |

## 4. Architecture

Offline-first MVVM with a repository layer. The local database is the only source of truth.

```
Compose UI (feature screens)
      │  observes StateFlow
ViewModels
      │  call
Use cases (domain: recurrence expansion, conflicts, free time, analytics)
      │  call
Repositories ──► Room DAOs ──► SQLite
      │
      ├─► ReminderScheduler (AlarmManager + WorkManager safety net)
      ├─► WidgetUpdater / NotificationUpdater
      └─► Importers: Google (read-only) · ICS · Backup
```

Rules:
- UI never touches DAOs or network clients.
- One event model for everything: classes, shifts, birthdays, time blocks are `Event` rows with an `eventType` and optional metadata tables.
- Imported data never mutates the engine's logic. Importers only write `Event` rows plus an external mapping row.
- Holidays are **not** stored as events. They live in their own tables and are merged with events at the UI layer through a common `CalendarItem` display model.

### Project structure (single module)

```
app/src/main/java/.../calendarplus/
  CalendarPlusApp.kt, MainActivity.kt
  di/                      Hilt (or manual) wiring
  navigation/              5 destinations: Calendar, Agenda, Planner, Statistics, Settings
  core/
    time/                  zone handling, DST helpers, all-day handling
    ui/ theme/             Material 3 components, theme
    notifications/         channels, permission helpers
  data/
    db/                    entities, DAOs, migrations, converters
    repo/                  repositories
    backup/                local backup format, restore
    prefs/                 DataStore
  domain/
    model/                 Event, Occurrence, CalendarItem, ...
    recurrence/            RRULE expansion, exceptions, series splitting
    conflicts/ freetime/ analytics/ countdown/
  feature/
    calendar/ agenda/ events/ schedules/ planner/
    annualevents/ holidays/ search/ statistics/ settings/
  integrations/
    ics/ google/           (google/ is isolated; deletable without touching the engine)
  widget/                  Glance widgets
  reminders/               AlarmManager, boot receiver, notification builder
```

## 5. Time and recurrence design

This is the most bug-prone part, so it is designed first.

- **Timed events:** store `startLocal` and `endLocal` (local date-time) plus `zoneId`, and derived UTC millis for indexed range queries.
- **All-day events:** store plain local dates, no zone, no UTC. They must never shift when the phone changes time zone.
- **Recurring events:** store `dtStartLocal` + `zoneId` + `durationMinutes` + `rrule`. Occurrences are expanded on demand for the visible date range, at wall-clock time in the event's zone, so a 10:00 class stays at 10:00 across DST.
- A nullable `recurrenceEndUtc` is stored so queries can skip finished series.
- **Exceptions:** `EventException` rows keyed by the original occurrence start. Types: cancelled, or modified (nullable override fields).
- **Edit scopes:**
  - *This occurrence:* write an exception.
  - *Entire series:* update the parent event.
  - *This and future:* set `UNTIL` on the old series and create a new series from that date forward. Exceptions after the split move to the new series.
- **Birthdays on 29 Feb:** policy needed (show on 28 Feb in non-leap years). Defaulting to that unless you object.
- **Testing note:** your phone's own time zone does not observe DST, so DST bugs will never show up on it. They must be caught by unit tests that run recurrence in zones such as America/New_York and Europe/London.

## 6. Library spikes (before committing)

| Need | Candidates | What the spike checks |
|---|---|---|
| RRULE expansion | `lib-recur` (dmfs): parses and iterates RFC 5545 rules including RDATE/EXDATE, tolerant parser. A small Kotlin RRule parser also exists but does not expand | Works on Android, maintained, handles BYDAY/BYSETPOS/UNTIL, adapts cleanly to `java.time`. Fallback: our own expander for the subset the UI can create, with strict handling of imported rules |
| ICS read/write | `ical4j` (proven on Android through DAVx5, but heavy and has had RFC edge-case bugs); `biweekly` as a lighter alternative | APK size, parse speed, malformed-file behavior, time-zone handling |

Each spike is a small JVM test project. Output: a one-page decision recorded in `docs/DECISIONS.md`.

## 7. Database design

Room 3, KSP, schema export enabled from migration zero, foreign keys on, DAOs `suspend`/`Flow`.

```
Calendar 1───* Event *───1 Category
                 │ 1
                 ├──* EventException        (per-occurrence overrides)
                 ├──* Reminder
                 ├──* ChecklistItem ──* ChecklistItemState (per occurrence)
                 ├──0..1 TimeBlock
                 ├──0..1 AnnualEvent        (birthday / anniversary metadata)
                 ├──* EventCompletion       (user-confirmed done, for analytics)
                 ├──0..1 ExternalMapping    (Google/ICS source ids)
                 └──0..1 Course ──* Attendance
Semester 1───* Course
WorkSchedule 1───* Event (shifts, via link table)
Countdown ──0..1 Event
ChecklistTemplate 1───* TemplateItem
HolidayCollection 1───* Holiday
```

Changes from the brief's suggested schema:

| Added/changed | Why |
|---|---|
| `Semester`, `Course`, `Attendance`, `WorkSchedule` | Academic and work metadata the brief requires but did not model |
| `ChecklistItemState` | A recurring event's checklist needs per-occurrence completion |
| `ChecklistTemplate`, `TemplateItem` | Reusable templates |
| `AnnualEvent` | Birthday/anniversary metadata; a birthday is an all-day yearly `Event` underneath |
| `EventCompletion` | Analytics must separate scheduled time from user-confirmed time |
| `ExternalMapping` gains an etag/hash column | Change detection on reimport |
| `RecurrenceRuleEntity` replaced by `rrule` text on `Event` | See decision 3 |
| `Checklist` table merged away | One checklist per event is enough; items hang off the event |

Other points:
- **Search:** full-text index over title, description, location. Room's FTS support under Room 3 is **TO VERIFY**. Fallback: indexed `LIKE` queries, fine at personal-calendar scale.
- **Preferences:** DataStore, not a table.
- **Migrations:** every schema change ships with a migration and a migration test. No destructive migrations, ever.

## 8. Reminders, notification and widgets

Design principle: **never poll.** Arm one alarm for the next thing that matters and re-arm when it fires.

- **Reminders:** a scheduler computes the next N upcoming reminder times from expanded occurrences and arms only the soonest with `AlarmManager`. When it fires, it posts the notification and arms the next.
- **Re-arm triggers:** boot completed, app updated, time or time-zone change, and any event/reminder edit.
- **Safety net:** a daily WorkManager job that re-syncs alarms in case one was lost.
- **Permissions on your Android 13 phone:** notification permission is a runtime prompt (API 33+). Exact-alarm rules differ across API 29/31/33/34. I will check the current Android docs and choose between `SCHEDULE_EXACT_ALARM` and `USE_EXACT_ALARM` at the start of the reminders milestone (**TO VERIFY**).
- **Persistent agenda notification:** an ongoing notification updated only at event boundaries and midnight, driven by the same alarm mechanism. Limitation: from Android 14 users can swipe ongoing notifications away. We re-post on the next update and document this.
- **Widgets (Glance 1.2.0):** compact, medium, large, plus an optional countdown widget. Refreshed at the same boundaries and on data changes. Light/dark via Glance theming.
- **Xiaomi/Redmi reality:** the manufacturer's battery management can delay or kill background work. Your phone is the real-world test; the app will include a Settings screen guiding the user to exempt it from battery restrictions.

## 9. External APIs and credentials

**Google Calendar (read-only import)**
- Needs a Google Cloud project, the Calendar API enabled, an OAuth consent screen, and an **Android OAuth client** registered with the package name and the **SHA-1 of your signing certificate** (debug and release keys differ, so both are registered).
- Scope: Calendar read-only. Calendar scopes are generally classed as sensitive (**TO VERIFY** in the Cloud Console), which only matters for public verification. For personal use, "testing" mode with yourself as a test user works.
- `AuthorizationClient` returns short-lived access tokens; refresh tokens normally require a backend. We have none, so reimport will sometimes show a quick re-consent prompt. This is by design, not a bug.
- No credentials are committed. Client IDs live in `local.properties` / CI secrets, with a documented template.

**Google Drive backup (optional)**
- Scope `drive.appdata` only (non-sensitive). Authorization is separate from Calendar. Note that this folder is hidden from the user and is removed if they disconnect the app from their Drive, so **local backup remains the primary safety net.**

## 10. Holidays — the hardest data problem

Findings from research:
- Nager.Date's v3 API is reported to end on 2027-01-31, v4 needs an API key, and the **data license is not stated** in the sources I found. Do not build on it.
- OpenHolidays is largely Europe-focused, and secondary sources disagree on its license (CC BY vs ODbL). Unclear for bundling.
- Lunar/religious holidays need a provisional flag and manual correction, as the brief requires.

Proposed approach, to be chosen when we reach this milestone:
1. Bundle a versioned JSON dataset as an app asset (works fully offline).
2. Optionally fetch dataset updates from a file in your own GitHub repo, only after user consent (keeps "no unnecessary data transmission").
3. Source the data via one of: Google's public holiday calendars through the same read-only Calendar API (**TO VERIFY** availability and terms), generating from an open-source holiday rules library at dev time (**TO VERIFY** coverage and license), or a hand-curated set for countries you choose.
4. Every dataset records its source, license and attribution, and flags provisional dates.

## 11. Milestones

Each milestone ends with a working app on your phone, passing tests, and a short report. We pause for your review after each.

**v0.1 — A usable offline calendar**
- **M0 Setup:** install Android Studio, create the project, run an empty app on your phone, create the GitHub repo (README, .gitignore, MIT license), version catalog, Hilt/KSP/Room 3 spike.
- **M1 Engine:** time model, recurrence, exceptions, database, repositories. Heavily unit-tested; minimal UI.
- **M2 Calendar UI:** month/week/day/agenda, event editor, categories, navigation shell.
- **M3 Recurrence UI and search:** edit scopes (this / future / all), exceptions, search.

**v0.2 — Daily usefulness**
- **M4 Reminders and agenda notification:** permissions, alarms, boot re-arming.
- **M5 Widgets:** compact, medium, large, refresh handling.
- **M6 Schedules and conflicts:** academic, work, conflict detection.

**v0.3 — Productivity and portability**
- **M7:** birthdays, anniversaries, countdowns, checklists and templates, time blocks, free-time detection.
- **M8:** ICS import/export, local backup and restore.

**v1.0 — Complete feature set**
- **M9 Google Calendar import** (with duplicate prevention and reimport).
- **M10 Holiday collections.**
- **M11 Analytics dashboard.**
- **M12 Drive backup, accessibility, performance, docs, release build.**

## 12. Testing strategy

| Layer | Tooling | Focus |
|---|---|---|
| Domain (JVM) | JUnit | Recurrence incl. DST in several zones, exceptions, series splitting, leap years, midnight-crossing, conflicts, free time, countdowns, analytics, ICS, backup validation |
| Database | Instrumented tests on the phone | CRUD, relationships, cascades, migrations, transactions |
| UI | Compose UI tests | Navigation, event create/edit, search, checklist, empty states |
| Integration | Instrumented + manual | Reminders firing, reboot re-arming, widget refresh, offline use, backup round-trip |
| Manual checklist | `docs/MANUAL_TESTS.md` | Reminder reliability on the Redmi under battery saver, time-zone change, restart |

Tests are written with each milestone, not at the end.

## 13. Risks and mitigations

| Risk | Mitigation |
|---|---|
| Time zone / DST recurrence bugs | Design in section 5; unit tests across several zones; no UTC-only storage for recurring or all-day events |
| Reminders delayed by Xiaomi battery management | Exact alarms, boot re-arming, WorkManager safety net, in-app battery guidance, real-device testing |
| AGP 9 / Hilt / KSP / Room 3 compatibility surprises | M0 spike before any feature code; documented fallback to manual DI |
| Tutorials and AI answers using Room 2 / old AGP APIs | All code follows the verified versions in section 3 |
| Holiday data license and coverage | Section 10: verify before bundling; record attribution |
| Google OAuth setup friction | Document it step by step; implement last among core features |
| Scope creep | Tiered releases; finish and test each tier before starting the next |
| Recurrence library limitations | Spike; strict-reject or report unsupported imported rules rather than guessing |

## 14. Documentation to produce

README.md, `docs/ARCHITECTURE.md`, `docs/DATABASE.md`, `docs/DEVELOPMENT.md`, `docs/FEATURES.md`, `docs/ROADMAP.md`, `docs/DECISIONS.md`, `docs/MANUAL_TESTS.md`. This file seeds ARCHITECTURE and ROADMAP.

## 15. Sources checked

- Room 3.0 release notes: https://developer.android.com/jetpack/androidx/releases/room3
- Room 3.0 announcement: https://android-developers.googleblog.com/2026/03/room-30-modernizing-room.html
- Glance releases: https://developer.android.com/jetpack/androidx/releases/glance
- WorkManager releases: https://developer.android.com/jetpack/androidx/releases/work
- Compose BOM: https://developer.android.com/jetpack/compose/bom
- Compose August 2026 release: https://android-developers.googleblog.com/2026/08/jetpack-compose-august-2026-release.html
- Android Gradle plugin 9 notes: https://developer.android.com/build/releases/agp-9-0-0-release-notes
- Android Studio releases: https://developer.android.com/studio/preview/features
- Google authorization on Android: https://developer.android.com/identity/authorization
- Drive appDataFolder: https://developers.google.com/workspace/drive/api/guides/appdata
- Drive scopes: https://developers.google.com/workspace/drive/api/guides/api-specific-auth
- lib-recur: https://github.com/dmfs/lib-recur
- Nager.Date: https://github.com/nager/Nager.Date
