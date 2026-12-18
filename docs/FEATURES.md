# CalendarPlus Feature Inventory & Optimization Audit

> Honest audit of the codebase migrated from `origin/spike/deps` (`8024ff6`) into `dev`.
> **Note:** Although commit `8024ff6` was labeled `"M7 completed, M8-M10 base set"`, **zero `M8–M10` features exist** in code.

## Feature Matrix

| Milestone | Feature Area | Status | Notes & Known Defects to Optimize (Phase 2) |
|---|---|---|---|
| **M0** | Project & Toolchain Setup | Done (Hygiene needed) | Hardcoded `versionCode`/`versionName` fixed in Phase 1; R8 release rules need Room/Hilt/lib-recur check; template `Example*Test` stubs remain |
| **M1** | Time & Recurrence Engine | Implemented | `splitSeries` mixes floating all-day `DTSTART` with UTC `UNTIL`; `expandRecurring*` loops from `dtStartLocal` without fast-forward or malformed-RRULE guard; zero DB migration tests (`1→5`); `observeOccurrences` lacks `Dispatchers.Default` & `IN` batching |
| **M2** | Calendar Views & Event Editor | Implemented | `CalendarViewMode.DAY` renders `Unit` without hourly timeline; `CalendarHeader` stays on month/year in Week/Day modes; `AgendaViewModel` caches `LocalDate.now()` at creation; `EventEditorViewModel.validate()` does not reject `endTime <= startTime`; `calendarSelectedDate` uses `remember` instead of `rememberSaveable` |
| **M2** | Settings & Categories | Partial | Categories can be added/deleted, not edited; no delete confirmation; `deleteCategory` doesn't refresh widgets |
| **M3** | Recurrence Scopes & Search | Implemented | `THIS_OCCURRENCE` ignores reminder/checklist scope; `SearchViewModel` lacks debounce, doesn't escape SQL `%`/`_`, and opens recurring results without `occurrenceStart`; fixed recurrence presets only |
| **M4** | Reminders & Daily Agenda | Implemented (Buggy) | **P0:** Single `REQ_REMINDER` alarm drops simultaneous reminders; uses `R.mipmap.ic_launcher` as notification `smallIcon`; `CalendarPlusApp.onCreate` never calls `scheduleNext()`; taps don't deep-link to event |
| **M5** | Glance Widgets (`5x1` / `5x2`) | Implemented (Polish needed) | Hardcoded dark surface (ignores light/dark Glance theme); `WeeklyCalendarWidget` can fall back to `5x1` below `100.dp`; unused `DetailedEventRow`; `DateTimeFormatter` allocated in Composable; `WidgetUpdater.updateAll()` runs even with 0 widgets |
| **M6** | Routine Schedules & Conflicts | Implemented (Data-loss risk) | **P0:** Editing or toggling `isActive` deletes & recreates `Event` rows, wiping exceptions, checklists, and reminders; `refreshConflicts` launches uncancelled coroutines per keystroke; `ConflictDetector.findExternalConflicts` produces `startTime > endTime` on midnight-crossing overlaps |
| **M7** | Birthdays & Anniversaries | Implemented | `AnnualEventsViewModel` freezes `LocalDate.now()` and `today..today+366` can duplicate today's event ("Today" + "+365d") |
| **M7** | Checklists & Templates | Implemented (Buggy) | **P0:** `replaceEventItems` deletes+reinserts items, cascading-deleting `ChecklistItemStateEntity` completion states; `ChecklistRepository` & `EventEditorViewModel` leak Room entities (`ChecklistModels.kt` unused) |
| **M7** | Free Time Finder | Implemented (Minimal) | `FreeTimeViewModel` embedded inside `FreeTimeScreen.kt` and computes during composition; hardcoded `08:00–22:00` / `30m` with no "Book slot" action |
| **M7** | Time Blocks & Countdowns | Missing | `EventType.TIME_BLOCK` exists in enum only; no dedicated Time Block UI or standalone `Countdown` feature |
| **M8** | ICS Import/Export & Local Backup | Not Started | Zero files exist |
| **M9** | Google Calendar Read-Only Import | Not Started | Zero files exist |
| **M10** | Holiday Collections | Not Started | Zero files exist |
| **M11** | Analytics Dashboard | Placeholder | `Statistics` tab renders `"Statistics — Coming in M11"` |
| **M12** | Drive Backup & Release Polish | Not Started | Zero files exist |
