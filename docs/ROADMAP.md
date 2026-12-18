# CalendarPlus Roadmap

> Development follows a strict **stabilize-before-expand** policy: complete Phase 1 (Foundations) and Phase 2 (Optimization & Bugfixes) on `dev` before implementing `M8+` features.

## Phase 1 — Foundations & Governance (Current)
- Clean two-branch workflow (`dev` + `main`; retired `spike/deps`).
- Hardened `.gitignore` and untracked `.idea/` IDE state.
- Configuration-cache-safe SemVer + monotonic `versionCode` via [version.properties](../version.properties).
- Multi-harness AI rules ([AGENTS.md](../AGENTS.md), [CLAUDE.md](../CLAUDE.md), [GEMINI.md](../GEMINI.md), `.agents/skills/`), `.githooks/`, CI workflow, and living `docs/`.

## Phase 2 — Optimization & Stabilization Gate (Completed on `dev`)
- **P0 Correctness & Data Safety:** Fixed simultaneous alarm batching, `ic_stat_calendar` icon, cold-start re-arm, in-place `ScheduleRepository` event updates, ID-preserving `ChecklistDao.syncEventItems`, all-day `DATE` `UNTIL` split, `EventEditorViewModel` end-time validation, and `ConflictDetector` midnight-crossing overlap.
- **P1 Clean Code & Performance:** Eliminated `Checklist*Entity` leaks, added `DateTicker` midnight reactivity, moved occurrence expansion to `Dispatchers.Default`, chunked SQL `IN` queries, debounced search & conflict checks, moved `ui/theme/` → `core/ui/theme/`, extracted `FreeTimeViewModel` and `EventEditorDialogs.kt`.
- **P2 Polish & Test Coverage:** Light/dark `GlanceTheme.colors` widgets, `WeeklyCalendarWidget` layout fix, category edit/delete confirmation, Room `1→5` migration & checklist sync instrumented tests (4/4 passing on S25 Ultra), and 21/21 JVM unit tests + `lintDebug` + `assembleRelease` passing.
- **Next Gate:** Complete [MANUAL_TESTS.md](MANUAL_TESTS.md) on device, then promote `dev` → `main` as `v0.2.0` via [.agents/skills/release-to-main/SKILL.md](../.agents/skills/release-to-main/SKILL.md).

## Upcoming Feature Tiers (Only After Phase 2 Gate)

### Tier `v0.3.x` — Productivity Completion & Portability
- **M7 Completion:** Dedicated Time Block scheduling + "Book Free Slot" flow + standalone `Countdown` feature.
- **M8 Portability:** ICS import/export (`ical4j` / `biweekly` spike in `DECISIONS.md`) and versioned local JSON backup/restore.

### Tier `v1.0.0` — Complete Feature Set
- **M9 Google Calendar Import:** Read-only import via Credential Manager / `AuthorizationClient` with `ExternalMapping` deduplication and isolated `integrations/google/`.
- **M10 Holiday Collections:** Offline-bundled JSON datasets with attribution/license metadata, provisional lunar flags, and optional consent-gated updates.
- **M11 Analytics Dashboard:** `EventCompletion` tracking (scheduled vs confirmed time) and Statistics screen.
- **M12 Release Polish:** Optional Google Drive `appDataFolder` backup, accessibility audit, R8 release verification, and `v1.0.0` release on `main`.
