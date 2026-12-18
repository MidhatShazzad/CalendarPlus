# CalendarPlus Feature Inventory

> Updated after Phase 2 stabilization & optimization pass (`0.2.0-dev.2`).

## Feature Matrix

| Milestone | Feature Area | Status | Notes |
|---|---|---|---|
| **M0** | Project & Toolchain Setup | Done | Versioning via `version.properties`, `.githooks/` + CI, template stubs removed, R8 `assembleRelease` verified |
| **M1** | Time & Recurrence Engine | Done | Timed/all-day/DST expansion, Feb 29 clamping, all-day `DATE` `UNTIL` split, safe RRULE parsing, Room `1→5` migration test passing, `Dispatchers.Default` expansion & chunked SQL `IN` |
| **M2** | Calendar Views & Event Editor | Done | Month/Week/Day header & grid, midnight-reactive `DateTicker`, `end > start` time validation, occurrence exception reload, `rememberSaveable` selection |
| **M2** | Settings & Categories | Done | Category add/edit/delete with confirmation, widget/notification refresh on category changes, version footer |
| **M3** | Recurrence Scopes & Search | Done | `This` / `This & future` / `Entire series`, debounced search with escaped SQL `LIKE` wildcards (fixed presets only; custom RRULE builder deferred if needed) |
| **M4** | Reminders & Daily Agenda | Done | Simultaneous trigger batching + Doze catch-up, monochrome `ic_stat_calendar` icon, event deep-link, cold-start scheduling, boot/TZ re-arming |
| **M5** | Glance Widgets (`5x1` / `5x2`) | Done | Light/dark `GlanceTheme.colors`, `WeeklyCalendarWidget` always renders weekly layout, `hasWidgets()` guard |
| **M6** | Routine Schedules & Conflicts | Done | In-place slot/event diffing (preserves exceptions, checklists, reminders), debounced conflict checks, midnight-crossing overlap fix |
| **M7** | Birthdays & Anniversaries | Done | Midnight-reactive countdowns, fixed duplicate-today range |
| **M7** | Checklists & Templates | Done | Domain-mapped `ChecklistItem`/`ChecklistTemplate`, ID-preserving `syncEventItems` (preserves per-occurrence completion states) |
| **M7** | Free Time Finder | Done | Extracted `FreeTimeViewModel` computing 7-day gaps off Main thread (custom working hours & "Book slot" flow queued under M7 completion) |
| **M7** | Time Blocks & Countdowns | Pending (`v0.3.x`) | `EventType.TIME_BLOCK` exists in enum; dedicated Time Block UI & standalone `Countdown` queued before M8 |
| **M8** | ICS Import/Export & Local Backup | Not Started | Queued after M7 completion |
| **M9** | Google Calendar Read-Only Import | Not Started | Queued for `v1.0.0` tier |
| **M10** | Holiday Collections | Not Started | Queued for `v1.0.0` tier |
| **M11** | Analytics Dashboard | Placeholder | `Statistics` tab renders `"Statistics — Coming in M11"` |
| **M12** | Drive Backup & Release Polish | Not Started | Queued for `v1.0.0` tier |
