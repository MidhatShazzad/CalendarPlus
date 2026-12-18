# CalendarPlus Roadmap

> Development follows a strict **stabilize-before-expand** policy: complete Phase 1 (Foundations) and Phase 2 (Optimization & Bugfixes) on `dev` before implementing `M8+` features.

## Phase 1 — Foundations & Governance (Current)
- Clean two-branch workflow (`dev` + `main`; retired `spike/deps`).
- Hardened `.gitignore` and untracked `.idea/` IDE state.
- Configuration-cache-safe SemVer + monotonic `versionCode` via [version.properties](../version.properties).
- Multi-harness AI rules ([AGENTS.md](../AGENTS.md), [CLAUDE.md](../CLAUDE.md), [GEMINI.md](../GEMINI.md), `.agents/skills/`), `.githooks/`, CI workflow, and living `docs/`.

## Phase 2 — Optimization & Stabilization Gate (Next, on `dev`)
Must pass all automated tests, lint, and [MANUAL_TESTS.md](MANUAL_TESTS.md) before merging to `main` (`v0.2.0`):
1. **P0 Correctness & Data Safety:**
   - Fix simultaneous alarm loss in `ReminderScheduler` + proper notification `smallIcon` + cold-start re-arm.
   - Fix `ScheduleRepository` in-place diff/update so schedule edits don't wipe `EventException`s, checklists, or reminders.
   - Fix `ChecklistDao.replaceEventItems` to preserve item IDs & `ChecklistItemStateEntity` completion states.
   - Fix `RecurrenceEngine.splitSeries` all-day `UNTIL` format (`yyyyMMdd`).
   - Fix `EventEditorViewModel` end-before-start time validation.
   - Fix `ConflictDetector.findExternalConflicts` midnight-crossing overlap calculation.
2. **P1 Clean Code & Performance:**
   - Eliminate `Checklist*Entity` leaks by mapping to `domain/model/ChecklistModels.kt`.
   - Fix frozen `LocalDate.now()` across ViewModels and duplicate today-birthday bug in `AnnualEventsViewModel`.
   - Add `.flowOn(Dispatchers.Default)` + chunked SQL `IN` queries in `CalendarRepository`, safe RRULE parsing/fast-forward in `RecurrenceEngine`, and debounced/cancelled jobs in `SearchViewModel` & `ScheduleBuilderViewModel`.
   - Move `ui/theme/` → `core/ui/theme/`, extract `FreeTimeViewModel`, split `EventEditorScreen`/`ViewModel`, remove dead code.
3. **P2 Polish & Test Coverage:**
   - Light/dark Glance theming + `WeeklyCalendarWidget` layout fix + `WidgetUpdater.hasWidgets()` guard.
   - Add Room migration tests (`1→2→3→4→5`) and JVM tests for all P0/P1 fixes.
4. **Release Gate:** Promote `dev` → `main` as `v0.2.0`.

## Upcoming Feature Tiers (Only After Phase 2 Gate)

### Tier `v0.3.x` — Productivity Completion & Portability
- **M7 Completion:** Dedicated Time Block scheduling + "Book Free Slot" flow + standalone `Countdown` feature.
- **M8 Portability:** ICS import/export (`ical4j` / `biweekly` spike in `DECISIONS.md`) and versioned local JSON backup/restore.

### Tier `v1.0.0` — Complete Feature Set
- **M9 Google Calendar Import:** Read-only import via Credential Manager / `AuthorizationClient` with `ExternalMapping` deduplication and isolated `integrations/google/`.
- **M10 Holiday Collections:** Offline-bundled JSON datasets with attribution/license metadata, provisional lunar flags, and optional consent-gated updates.
- **M11 Analytics Dashboard:** `EventCompletion` tracking (scheduled vs confirmed time) and Statistics screen.
- **M12 Release Polish:** Optional Google Drive `appDataFolder` backup, accessibility audit, R8 release verification, and `v1.0.0` release on `main`.
