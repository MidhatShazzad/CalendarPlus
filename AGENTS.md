# CalendarPlus — AI Harness & Developer Governance

> Single source of truth for all AI coding harnesses (Antigravity, Claude Code, Codex, Cursor, Gemini CLI) and human contributors.

## 1. Project Purpose & Core Philosophy

**CalendarPlus** is a lightweight, offline-first personal calendar and schedule manager for Android (Kotlin + Jetpack Compose + Material 3 + Room 3 + Hilt + WorkManager + Glance).
- The local SQLite database (`CalendarDatabase`) is the **only source of truth**.
- **Optimize & Debug Before New Features (Mandatory):** Do **not** implement new milestones (`M8+`) while existing features have known P0/P1 bugs, architectural leaks, dead code, or failing/missing tests.
- Always follow the engineering loop:
  1. **Read & Understand:** Inspect [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), [docs/FEATURES.md](docs/FEATURES.md), [docs/DATABASE.md](docs/DATABASE.md), and [docs/ROADMAP.md](docs/ROADMAP.md) before modifying code.
  2. **Fix & Optimize First:** Resolve bugs, remove entity/layer leaks, fix concurrency/performance issues, and simplify oversized files.
  3. **Test & Verify:** Write/update JUnit and Room tests; run `./gradlew testDebugUnitTest lintDebug`.
  4. **Document & Bump Version:** Update `docs/`, `CHANGELOG.md`, and `version.properties`.
  5. **Commit to `dev`:** Never commit unverified code or directly commit to `main`.

## 2. Git Branching & Versioning Law

- **Strictly two long-lived branches:** `dev` (all active development) and `main` (production-ready releases only).
- **Never commit directly to `main`.** Work on `dev` (or short-lived branches off `dev`). Promote `dev` → `main` only after all automated checks and [docs/MANUAL_TESTS.md](docs/MANUAL_TESTS.md) pass.
- **Versioning (`version.properties`):** Never hardcode `versionCode` or `versionName` in `app/build.gradle.kts`. Use `./scripts/bump-version.ps1` (Windows) or `./scripts/bump-version.sh` (POSIX):
  - `build`: routine `dev` iterations (`0.2.0-dev.1` → `0.2.0-dev.2`)
  - `patch`: bugfixes & optimization passes (`0.2.x`)
  - `minor`: completed roadmap milestone tier (`0.3.0`, etc.)
  - `major`: `1.0.0` complete release or breaking change
  - `release`: clears `VERSION_PRERELEASE` right before `dev` → `main` merge
- **Commits:** Use Conventional Commits (`feat:`, `fix:`, `perf:`, `refactor:`, `docs:`, `test:`, `chore:`, `build:`, `ci:`). Ensure Git hooks are enabled (`./scripts/install-hooks.ps1`).
- **Ignore Hygiene:** Never commit `.idea/`, `local.properties`, `*.jks`, `*.keystore`, `google-services.json`, `.env*`, or OAuth client secrets.

## 3. Verified Toolchain & Stack Rules

Check [docs/DECISIONS.md](docs/DECISIONS.md) and [gradle/libs.versions.toml](gradle/libs.versions.toml) before introducing libraries or APIs:
- **Single Gradle module:** `:app` (`io.github.midhatshazzad.calendarplus`), package-by-feature.
- **AGP `9.5.3` with built-in Kotlin (`2.2.10`):** NEVER apply `org.jetbrains.kotlin.android`.
- **Room 3 (`3.0.1`, `androidx.room3`):** KSP codegen, `suspend`/`Flow` DAOs, exported schemas in `app/schemas/`. NEVER use Room 2 APIs (`androidx.room`) or `fallbackToDestructiveMigration`. Every schema change requires a `Migration(N, N+1)`, exported schema JSON, and a migration test.
- **Compose BOM `2026.08.00`**, **Hilt `2.60.1` + KSP `2.3.8`**, **Glance `1.2.0`**, **WorkManager `2.12.0`**, **`lib-recur` `0.17.1`**.

## 4. Architecture & Domain Invariants

- **Strict layer direction:** `feature/*` (Compose + ViewModel) → `domain/*` → `data/*` (repositories, Room DAOs/entities, prefs).
  - `feature/*` and ViewModels MUST NOT import Room `*Entity` or `*Dao` classes; map via `EntityMappers.kt` to `domain/model/*`.
  - `domain/*` MUST stay pure Kotlin (`java.time`, `lib-recur`, stdlib) — zero Android/Room imports.
  - `integrations/google/` must remain isolated and removable without affecting the core engine.
- **Time & Recurrence:**
  - **Timed events:** store `startLocal` + `endLocal` + `zoneId` + derived UTC millis for indexed range queries.
  - **All-day events:** store plain `LocalDate` only — zero timezone or UTC conversion.
  - **Recurring events:** store `rrule` string + wall-clock `startLocal` + `zoneId` + `durationMinutes`; expand on demand across DST boundaries. All recurrence tests MUST include DST zones (`America/New_York`, `Europe/London`) and Feb 29 leap-year behavior.
  - **Never freeze `LocalDate.now()`** as a ViewModel property; derive dates dynamically or via flow so midnight crossings update UI.
- **Alarms & Widgets:** Never poll. Arm `AlarmManager` for upcoming triggers/boundaries with `WorkManager` daily safety net (`ReminderSyncWorker`), and ensure simultaneous trigger timestamps are never dropped.

## 5. Definition of Done (Every Task on `dev`)

- [ ] Code adheres to clean boundaries (no entity leaks, no uncancelled coroutine races, no dead code).
- [ ] Unit/DB tests added or updated; `./gradlew testDebugUnitTest lintDebug` passes.
- [ ] `version.properties` bumped and `CHANGELOG.md` updated.
- [ ] Relevant `docs/` files (`FEATURES.md`, `ARCHITECTURE.md`, `DATABASE.md`, `DECISIONS.md`) updated to match reality.
- [ ] `git status` shows zero `.idea/`, secret, or untracked junk files.
