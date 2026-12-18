# CalendarPlus

A lightweight, offline-first personal calendar, routine planner, and schedule manager for Android.

**Status:** Active development on `dev` (`0.2.0-dev.1`). Core calendar, recurrence, reminders, Glance widgets, routine schedules, checklists, and free-time features (`M0–M7` partial) are implemented and undergoing stabilization/optimization before `M8+` (`ICS`, backup, Google Calendar import, holidays, analytics) and production promotion to `main`.

## Features (Current & Planned)
- **Implemented (`M0–M7` partial):** Month/Week/Day calendar views, 30-day Agenda, Event Editor (timed & all-day, categories, color presets, recurring series with `This` / `This & future` / `Entire series` edit scopes), search, exact-alarm reminders + persistent daily agenda notification, Jetpack Glance home-screen widgets (`5x1` compact & `5x2` weekly), Routine Schedule Builder with conflict detection, Birthdays & Anniversaries countdowns, event checklists & templates, and 7-day free-time finder.
- **Planned (`M8–M12`):** Time blocks & standalone countdowns, ICS import/export, local backup/restore, read-only Google Calendar import, offline-bundled holiday collections, analytics dashboard, Google Drive `appDataFolder` backup, and release polish.

## Tech Stack
- **Language & Build:** Kotlin (`2.2.10` built-in via AGP `9.5.3`), Gradle `9.6.0`, Version Catalog (`gradle/libs.versions.toml`)
- **UI:** Jetpack Compose (BOM `2026.08.00`), Material 3, Navigation Compose (`2.10.2`)
- **Data & DI:** Room 3 (`3.0.1`, `androidx.room3` + `sqlite-bundled`), Hilt (`2.60.1`) + KSP (`2.3.8`)
- **Scheduling & Recurrence:** `lib-recur` (`0.17.1`), `AlarmManager`, WorkManager (`2.12.0`), Jetpack Glance (`1.2.0`)

## Branching & Versioning
- **`dev`:** Default active development branch. All features, optimizations, and fixes land here first.
- **`main`:** Production-only branch. Merged from `dev` and tagged (`vX.Y.Z`) only after automated tests, lint, builds, and device checks pass.
- **Version source of truth:** [version.properties](version.properties) (bumped via `scripts/bump-version.ps1` or `scripts/bump-version.sh`).

## Quickstart
1. Enable Git hooks once after cloning:
   ```powershell
   ./scripts/install-hooks.ps1
   ```
2. Open in Android Studio (JDK 25 / Android SDK Platform 37) and run unit tests:
   ```powershell
   ./gradlew testDebugUnitTest lintDebug
   ```

## Documentation
- [AI Harness Governance](AGENTS.md)
- [Architecture](docs/ARCHITECTURE.md)
- [Database Schema](docs/DATABASE.md)
- [Feature Inventory & Audit](docs/FEATURES.md)
- [Roadmap](docs/ROADMAP.md)
- [Development & Git Guide](docs/DEVELOPMENT.md)
- [Technical Decisions (ADRs)](docs/DECISIONS.md)
- [Manual Device Tests](docs/MANUAL_TESTS.md)
- [Changelog](CHANGELOG.md)

## License
MIT. See [LICENSE](LICENSE).
