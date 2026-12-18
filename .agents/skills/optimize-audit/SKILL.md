---
name: optimize-audit
description: >-
  Audit and optimize an existing CalendarPlus feature slice before implementing new features.
  Use when debugging, refactoring, or stabilizing M0-M7 code on the dev branch.
---

# Optimize & Audit Existing Feature Workflow

Use this workflow whenever improving existing code before moving on to new milestones (`M8+`).

## Steps

1. **Read current state:**
   - Check [docs/FEATURES.md](../../docs/FEATURES.md) and [docs/ARCHITECTURE.md](../../docs/ARCHITECTURE.md) for known defects in the target feature.
   - Read the feature's Screen, ViewModel, Repository, DAO, and Domain classes in full.
2. **Audit against invariants:**
   - **Layer leaks:** Does the ViewModel or UI import `*Entity` or `*Dao`? Move to `domain/model/*` + `EntityMappers.kt`.
   - **Time & midnight bugs:** Is `LocalDate.now()` or `ZoneId.systemDefault()` cached as a static ViewModel field? Replace with reactive/dynamic lookup.
   - **Data safety:** Do edits or toggles delete and recreate parent `Event` or `ChecklistItem` rows (destroying `EventException` or `ChecklistItemState` via `CASCADE`)? Switch to in-place diff/update.
   - **Concurrency & threading:** Are heavy recurrence expansions on the Main collector thread (add `.flowOn(Dispatchers.Default)`), or are rapid input updates launching uncancelled coroutines (use `Job?.cancel()` or `debounce` + `flatMapLatest`)?
   - **Validation & edge cases:** Check end-before-start validation, DST (`America/New_York`, `Europe/London`), Feb 29 leap years, midnight-crossing overlaps, and SQLite `IN` clause sizes (`<= 500`).
3. **Refactor cleanly:**
   - Extract oversized UI/ViewModel files (> ~350 lines) into focused components.
   - Remove dead/unused private helpers and template stub files.
4. **Verify:**
   - Add or expand JVM unit tests (plus instrumented DB/UI tests where relevant).
   - Run `./gradlew testDebugUnitTest lintDebug assembleDebug`.
5. **Update docs & version:**
   - Update `docs/FEATURES.md`, `CHANGELOG.md`, and run `./scripts/bump-version.ps1 patch` (or `build`).
