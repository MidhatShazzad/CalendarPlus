# Changelog

All notable changes to **CalendarPlus** are documented in this file.
Format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Fixed
- **Simultaneous Reminders (`ReminderTriggerCalculator`, `ReminderScheduler`, `ReminderReceiver`, `AgendaNotificationManager`):** Batched all reminders sharing the earliest trigger timestamp plus Doze-delayed triggers (`deliverDueBetween`) so co-occurring reminders are never dropped; replaced `R.mipmap.ic_launcher` notification icon with monochrome `ic_stat_calendar`; added event deep-linking on notification tap and cold-start alarm scheduling in `CalendarPlusApp`.
- **Schedule Editing Data Loss (`ScheduleRepository`, `ScheduleBuilderViewModel`):** Updated active schedule slots and linked `Event` rows in-place by `slot.eventId` instead of deleting and recreating events, preserving `EventException` overrides, checklists, and custom reminders; cancelled in-flight conflict checks with 150ms debounce.
- **Checklist State Preservation (`ChecklistDao`, `ChecklistRepository`, `EventEditorViewModel`):** Replaced destructive `replaceEventItems` with ID-preserving `syncEventItems` so `ChecklistItemStateEntity` completion history survives edits and reordering; scoped `THIS_OCCURRENCE` edits away from mutating series-wide checklists.
- **All-Day Series Split (`RecurrenceEngine`, `TimeUtils`):** Formatted `UNTIL` as RFC 5545 `DATE` (`yyyyMMdd`) for all-day series splits across non-UTC timezones and added safe RRULE parsing (`parseRuleOrNull`) plus pre-window skipping.
- **Event Editor Validation (`EventEditorViewModel`):** Enforced `end > start` date/time validation (`validateEventRange`) with inline error display and loaded existing `EventException` overrides when re-editing an occurrence.
- **Midnight-Crossing Conflicts (`ConflictDetector`):** Computed overlaps in `ZonedDateTime` before extracting `LocalTime` so overnight events report valid `startTime < endTime` intervals.
- **Stale Dates & Concurrency (`DateTicker`, `CalendarRepository`, ViewModels):** Replaced frozen `LocalDate.now()` properties in `AgendaViewModel`, `AnnualEventsViewModel`, `FreeTimeViewModel`, and `CalendarViewModel` with midnight-reactive `DateTicker`; fixed duplicate today-birthday range (`today..today.plusYears(1).minusDays(1)`); added `Dispatchers.Default` `.flowOn`, chunked SQL `IN` batches (`<= 500`), `Mutex` on `ensureDefaultCalendar`, debounced search + SQL `LIKE` escaping, and category refresh hooks.
- **Compose Lint & Widgets (`CalendarScreen`, `ScheduleBuilderScreen`, `CalendarWidget`, `WeeklyCalendarWidget`, `WidgetUpdater`):** Replaced `Locale.getDefault()` in Composables with `LocalLocale.current.platformLocale`; switched widgets to light/dark `GlanceTheme.colors`; ensured `WeeklyCalendarWidget` always renders weekly layout; guarded `WidgetUpdater.updateAll()` with `hasWidgets()`.

### Changed
- Eliminated Room entity leaks in `ChecklistRepository` and `EventEditorViewModel` by mapping to `domain/model/ChecklistModels.kt`.
- Moved `ui/theme/` to `core/ui/theme/`, extracted `FreeTimeViewModel` out of `FreeTimeScreen.kt`, extracted `EventEditorDialogs.kt` out of `EventEditorScreen.kt`, reordered `CalendarDatabase` migrations (`1→2→3→4→5`), and added category edit/delete confirmation + app version footer in `SettingsScreen`.
- Added Room `1→5` schema migration & checklist sync instrumented tests (`CalendarDatabaseTest`) and JVM tests (`ReminderTriggerCalculatorTest`, `EventEditorValidationTest`, `RecurrenceEngineTest`, `ConflictDetectorTest`).

### Added
- Project governance foundations on `dev` (`0.2.0-dev.1`):
  - Multi-harness AI instructions (`AGENTS.md`, `GEMINI.md`, `CLAUDE.md`) and `.agents/skills/` workflows (`optimize-audit`, `room-migration`, `release-to-main`).
  - Configuration-cache-safe versioning via `version.properties` wired into `app/build.gradle.kts`, plus `scripts/bump-version.ps1` / `.sh`.
  - Git hooks (`.githooks/pre-commit`, `commit-msg`, `pre-push`) and GitHub Actions CI + `main` release gate (`.github/workflows/ci.yml`).
  - Full `docs/` suite (`ARCHITECTURE.md`, `DATABASE.md`, `FEATURES.md`, `ROADMAP.md`, `DEVELOPMENT.md`, `MANUAL_TESTS.md`, archived `BRIEF_PLAN.md`, and ADR-005..007).
- Untracked machine-specific `.idea/` files and hardened root `.gitignore`.
- Consolidated branches to `dev` (migrated from `spike/deps` commit `8024ff6`) and `main`.

### Baseline (Prior Unversioned `M0–M7` Work on `spike/deps`)
- Single-module `:app` setup with AGP `9.5.3`, Compose BOM `2026.08.00`, Room 3 `3.0.1`, Hilt `2.60.1`, WorkManager `2.12.0`, Glance `1.2.0`, `lib-recur` `0.17.1`.
- Room 3 database `v5` with 11 entities, exported schemas (`1.json`–`5.json`), and migrations `1→5`.
- Core calendar (`CalendarScreen`, `AgendaScreen`, `EventEditorScreen`, `SearchScreen`, `SettingsScreen`), recurrence expansion (`RecurrenceEngine`), exact-alarm reminders & daily agenda notification, Glance widgets (`5x1` / `5x2`), routine schedule builder & conflict detector, annual countdowns, event checklists/templates, and 7-day free-time finder.
