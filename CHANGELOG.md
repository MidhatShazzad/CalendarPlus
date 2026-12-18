# Changelog

All notable changes to **CalendarPlus** are documented in this file.
Format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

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
