# CalendarPlus Database Schema

**Engine:** Room 3 (`androidx.room3` `3.0.1`) with KSP (`2.3.8`) and `BundledSQLiteDriver` (`androidx.sqlite:sqlite-bundled` `2.7.1`).
**Database file:** `calendar_plus.db`
**Current version:** `5` (`exportSchema = true`, schemas exported to `app/schemas/io.github.midhatshazzad.calendarplus.data.db.CalendarDatabase/`).

> [!IMPORTANT]
> Destructive migrations are **strictly forbidden**. Every schema version change must ship with an explicit `Migration(N, N+1)`, exported schema JSON, and a verified migration test. See [.agents/skills/room-migration/SKILL.md](../.agents/skills/room-migration/SKILL.md).

## Current Entities (`v5` — 11 Tables)

```
calendars 1───* events *───1 categories
                  │
                  ├──* event_exceptions        (unique: eventId + originalStartLocal)
                  ├──* reminders
                  └──* checklist_items ──* checklist_item_states (PK: checklistItemId + occurrenceStartLocal)

checklist_templates 1───* checklist_template_items

routine_schedules 1───* routine_slots ──0..1 events (ON DELETE SET NULL)
```

| Table | Entity Class | Purpose | Key Constraints / Indices |
|---|---|---|---|
| `calendars` | `CalendarEntity` | Local calendars with visibility & default flag | PK `id` |
| `categories` | `CategoryEntity` | User-defined event categories & colors | PK `id` |
| `events` | `EventEntity` | Unified events, timed/all-day/recurring | FK `calendarId` (`CASCADE`), FK `categoryId` (`SET_NULL`), Indices on `(startUtcMillis, endUtcMillis)`, `(startDate, endDate)`, `(rrule, recurrenceEndUtcMillis)` |
| `event_exceptions` | `EventExceptionEntity` | Per-occurrence cancellations & field overrides | FK `eventId` (`CASCADE`), FK `overrideCategoryId` (`SET_NULL`), Unique index `(eventId, originalStartLocal)` |
| `reminders` | `ReminderEntity` | `minutesBefore` triggers per event | FK `eventId` (`CASCADE`), Index `eventId` |
| `checklist_items` | `ChecklistItemEntity` | Ordered checklist items on an event | FK `eventId` (`CASCADE`), Index `eventId` |
| `checklist_item_states` | `ChecklistItemStateEntity` | Per-occurrence completion toggle | Composite PK `(checklistItemId, occurrenceStartLocal)`, FK `checklistItemId` (`CASCADE`) |
| `checklist_templates` | `ChecklistTemplateEntity` | Reusable checklist templates | PK `id` |
| `checklist_template_items` | `ChecklistTemplateItemEntity` | Ordered template items | FK `templateId` (`CASCADE`), Index `templateId` |
| `routine_schedules` | `RoutineScheduleEntity` | Semester/work/routine schedule headers | PK `id` |
| `routine_slots` | `RoutineSlotEntity` | Weekly routine slots linked to generated events | FK `scheduleId` (`CASCADE`), FK `eventId` (`SET_NULL`), Indices `scheduleId`, `eventId` |

## Migration History

| Migration | Schema Change | Status |
|---|---|---|
| `1 → 2` | Added `events.colorArgb` and `event_exceptions.overrideColorArgb` | Implemented & verified (`CalendarDatabaseTest.migrate_1To5_preservesDataAndValidatesSchema`) |
| `2 → 3` | Created `reminders` table + `index_reminders_eventId` | Implemented & verified (`CalendarDatabaseTest.migrate_1To5_preservesDataAndValidatesSchema`) |
| `3 → 4` | Created `routine_schedules`, `routine_slots`, and indices | Implemented & verified (`CalendarDatabaseTest.migrate_1To5_preservesDataAndValidatesSchema`) |
| `4 → 5` | Created `checklist_items`, `checklist_item_states`, `checklist_templates`, `checklist_template_items` | Implemented & verified (`CalendarDatabaseTest.migrate_1To5_preservesDataAndValidatesSchema`) |

## Preferences (Non-SQLite)
- `AppPreferences` currently uses `SharedPreferences` (`"calendar_plus_prefs"`) for `agenda_notification_enabled` (planned migration to DataStore if settings expand).

## Planned Tables (`M8–M11`, Not Yet Implemented)
- `external_mappings` (Google/ICS external ID + etag/hash for duplicate-safe reimport)
- `holiday_collections` and `holidays` (bundled + optional GitHub-updated datasets)
- `event_completions` (user-confirmed completion for M11 analytics)
- `countdowns` / `time_blocks` (if dedicated metadata is needed beyond `EventType`)
