# Architecture & Technical Decisions

## ADR-001: Single-Module Package-by-Feature Structure
- **Status:** Accepted (M0)
- **Decision:** Keep a single `:app` Gradle module organized by feature (`core/`, `data/`, `domain/`, `feature/`, `integrations/`, `widget/`, `reminders/`).
- **Rationale:** Faster Gradle configuration and builds while developing solo; clean package boundaries allow splitting into modules later if needed.

## ADR-002: Toolchain & Dependency Stack (M0 Spike)
- **Status:** Accepted (M0)
- **Verified Stack:**
  - AGP `9.5.3` (built-in Kotlin `2.2.10`, no `org.jetbrains.kotlin.android` plugin)
  - `compileSdk = 37`, `minSdk = 29`, `targetSdk = 37`
  - Compose BOM `2026.08.00`
  - Hilt `2.60.1` + KSP `2.3.8`
  - Room 3 `3.0.1` (`androidx.room3` + `androidx.sqlite:sqlite-bundled` `2.7.1`)
  - WorkManager `2.12.0`, Glance `1.2.0`
- **Verification:** `CalendarPlusApp` + `MainActivity` + `SpikeDatabase` compiled and ran on Redmi Note 11S (Android 13) with incrementing launch count.

## ADR-003: Package ID
- **Status:** Accepted (M0)
- **Decision:** `io.github.midhatshazzad.calendarplus`

## ADR-004: RRULE Expansion Library (`lib-recur`)
- **Status:** Accepted (M1 Spike)
- **Decision:** Use `org.dmfs:lib-recur:0.17.1` for RFC 5545 RRULE parsing and expansion, adapted to `java.time`.
- **Verification:** `LibRecurSpikeTest` passed 4/4 JVM unit tests covering `BYDAY`, `BYSETPOS`, `UNTIL`, and wall-clock time preservation across DST transitions in `America/New_York` and `Europe/London`.

## ADR-005: Two-Branch Git Strategy (`dev` and `main`)
- **Status:** Accepted (Foundations)
- **Decision:** Maintain strictly two long-lived branches: `dev` for all active engineering and `main` for verified, production-ready releases. Retired `spike/deps` after promoting its commit (`8024ff6`) to `dev`.
- **Rationale:** Keeps `main` deployable at all times while giving solo and AI-assisted development a safe integration branch enforced by `.githooks/` and GitHub Actions.

## ADR-006: Single-Source SemVer Versioning (`version.properties`)
- **Status:** Accepted (Foundations)
- **Decision:** Store `VERSION_MAJOR`, `VERSION_MINOR`, `VERSION_PATCH`, `VERSION_BUILD`, `VERSION_PRERELEASE`, and monotonic `VERSION_CODE` in root `version.properties`, read by `app/build.gradle.kts` via Gradle's configuration-cache-safe `providers.fileContents` API.
- **Rationale:** Guarantees deterministic, monotonically increasing Android `versionCode` and clear SemVer `versionName` across humans, CI, and AI harnesses without modifying Gradle scripts per release.

## ADR-007: Optimize-Before-New-Features Governance
- **Status:** Accepted (Foundations)
- **Decision:** Require all contributors and AI harnesses (`AGENTS.md`) to audit, fix known P0/P1 defects, clean up layer violations, and pass tests on existing features before implementing new roadmap milestones (`M8+`).
- **Rationale:** Prevents compounding technical debt and regressions in vibe-coded iterations.
