# CalendarPlus Architecture

## Overview

CalendarPlus follows an **offline-first MVVM + Repository** architecture inside a single `:app` Gradle module (`io.github.midhatshazzad.calendarplus`), organized by feature and responsibility. The local Room 3 SQLite database is the single source of truth.

```
Compose UI (feature/*)
      │  observes StateFlow
ViewModels (feature/*)
      │  calls
Domain Engine & Models (domain/*)   ── pure Kotlin (java.time, lib-recur)
      │  called by / supplied by
Repositories (data/repo/*) ──► Room 3 DAOs & Entities (data/db/*) ──► SQLite
      │
      ├─► Reminders (reminders/*: AlarmManager + WorkManager safety net)
      ├─► Widgets (widget/*: Jetpack Glance 5x1 / 5x2)
      └─► Integrations (planned M8+: integrations/ics, integrations/google)
```

## Package Map (`app/src/main/java/io/github/midhatshazzad/calendarplus/`)

| Package | Current Contents | Target Boundary Rules |
|---|---|---|
| Root | `CalendarPlusApp`, `MainActivity` | App startup, notification channel init, Compose root host |
| `di/` | `AppModule` | Hilt `@Singleton` database & DAO bindings |
| `navigation/` | `CalendarPlusNav` | Bottom bar (5 tabs: Calendar, Agenda, Planner, Stats, Settings) + modal routes (`search`, `annual_events`, `free_time`, `event_editor`, `schedule_builder`) |
| `core/` | `time/TimeUtils`, `time/DateTicker`, `notifications/NotificationChannels`, `ui/ColorPresets`, `ui/OccurrenceCard`, `ui/theme/` | Shared utilities & Material 3 UI primitives |
| `data/` | `db/` (`CalendarDatabase`, `Entities`, `Daos`, `ChecklistDao`, `Converters`, `EntityMappers`), `prefs/AppPreferences`, `repo/` (`CalendarRepository`, `ChecklistRepository`, `ScheduleRepository`) | Owns persistence & maps Room entities to `domain/model/*` |
| `domain/` | `model/` (`CalendarModels`, `ChecklistModels`, `ScheduleModels`), `recurrence/RecurrenceEngine`, `conflicts/ConflictDetector`, `freetime/FreeTimeFinder`, `reminders/ReminderTriggerCalculator` | Pure Kotlin business logic; zero Android/Room imports |
| `feature/` | `calendar/`, `agenda/` (`AgendaScreen`, `FreeTimeScreen`, `FreeTimeViewModel`), `events/` (`EventEditorScreen`, `EventEditorDialogs`, `EventEditorViewModel`), `planner/` (`Planner`, `ScheduleBuilder`, `AnnualEvents`), `search/`, `settings/` | Compose screens + Hilt ViewModels |
| `reminders/` | `ReminderScheduler`, `ReminderReceiver`, `AgendaNotificationManager`, `ReminderSyncWorker` | Never-poll alarm scheduling & persistent agenda notification |
| `widget/` | `CalendarWidget`, `WeeklyCalendarWidget`, `CalendarWidgetReceiver`, `WeeklyCalendarWidgetReceiver`, `WidgetUpdater` | Glance home-screen widgets |

## Core Design Invariants

1. **Unified Event Model:** Standard events, classes, work shifts, birthdays, anniversaries, and time blocks are `Event` rows distinguished by `EventType` plus optional metadata tables.
2. **Time & DST Rules (`TimeUtils`, `RecurrenceEngine`):**
   - **Timed single events:** store `startLocal`, `endLocal`, `zoneId`, and derived `startUtcMillis` / `endUtcMillis` for indexed range queries.
   - **All-day events:** store plain `startDate` / `endDate` (`LocalDate`) with no zone or UTC conversion so they never shift across time zones.
   - **Recurring events:** store wall-clock `startLocal` + `zoneId` + `durationMinutes` + RFC 5545 `rrule` string + nullable `recurrenceEndUtcMillis`. Occurrences expand on demand via `lib-recur`, preserving wall-clock time across DST transitions.
   - **Feb 29 annual rule:** `TimeUtils.resolveAnnualDate` clamps Feb 29 birthdays/anniversaries to Feb 28 in non-leap years.
   - **Series edits:** `THIS_OCCURRENCE` writes an `EventException`; `ENTIRE_SERIES` updates the parent `Event`; `THIS_AND_FUTURE` truncates the parent with `UNTIL` and moves future exceptions atomically via `EventDao.applySeriesSplit`.
3. **Never-Poll Scheduling:** `ReminderScheduler` arms `AlarmManager` (`setExactAndAllowWhileIdle` when permitted) for the next reminder and next agenda/widget boundary (event start/end or midnight), re-armed by `ReminderReceiver` (on fire, boot, package replace, time/timezone change) and backed up by `ReminderSyncWorker` (24-hour `WorkManager` job).

## Remaining Structural Notes

- `EventEditorViewModel.kt` (~410 lines) can be further split into checklist/reminder sub-delegates if M8+ expands editor scope.
- `AppPreferences` uses `SharedPreferences`; migrate to DataStore when M8+ adds backup/holiday/UI preferences.
