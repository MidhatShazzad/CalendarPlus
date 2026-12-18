# Development & Git Workflow Guide

## 1. Local Environment Setup
- **JDK:** Gradle Daemon toolchain targets **JDK 25** (`gradle/gradle-daemon-jvm.properties`, Foojay resolver configured in `settings.gradle.kts`).
- **Android SDK:** `app/build.gradle.kts` currently configures `compileSdk = 37` and `targetSdk = 37` (`minSdk = 29`). Ensure **Android SDK Platform 37** is installed via Android Studio SDK Manager and either `ANDROID_HOME` or `local.properties` (`sdk.dir=...`) is set.
- **Git Hooks (Required once per clone):**
  ```powershell
  # Windows PowerShell
  ./scripts/install-hooks.ps1
  ```
  ```sh
  # macOS / Linux / Git Bash
  ./scripts/install-hooks.sh
  ```

## 2. Common Gradle Commands
```powershell
# Run JVM unit tests (fast feedback)
./gradlew testDebugUnitTest

# Run Android Lint
./gradlew lintDebug

# Build debug APK
./gradlew assembleDebug

# Run instrumented tests on connected device / emulator
./gradlew connectedDebugAndroidTest
```

## 3. Branching Model (`dev` and `main`) — Quick Guide

CalendarPlus uses **only two branches**:
- **`dev`**: Where all daily coding, Vibe-coding sessions, bugfixes, and feature work happen.
- **`main`**: Production-ready snapshots only. **Never commit directly to `main`.**

### Daily Work on `dev`
1. Make sure you are on `dev` and up to date:
   ```powershell
   git checkout dev
   git pull origin dev
   ```
2. Make your edits, run `./gradlew testDebugUnitTest lintDebug`, and update docs/`CHANGELOG.md`.
3. Bump the version in [version.properties](../version.properties):
   ```powershell
   ./scripts/bump-version.ps1 build   # Routine dev iteration (e.g. 0.2.0-dev.1 -> 0.2.0-dev.2)
   ./scripts/bump-version.ps1 patch   # Bugfix / optimization milestone
   ./scripts/bump-version.ps1 minor   # New milestone tier
   ```
4. Commit using [Conventional Commits](https://www.conventionalcommits.org/) (`feat:`, `fix:`, `perf:`, `refactor:`, `docs:`, `test:`, `chore:`) and push to `dev`:
   ```powershell
   git add -A
   git commit -m "fix(reminders): schedule all events sharing a trigger minute"
   git push origin dev
   ```

### Promoting `dev` → `main` (Only When Production-Ready)
Only promote after all tests, lint, release build, and [MANUAL_TESTS.md](MANUAL_TESTS.md) pass on `dev`:
1. Strip the `-dev` prerelease tag and finalize `CHANGELOG.md`:
   ```powershell
   ./scripts/bump-version.ps1 release
   # Edit CHANGELOG.md with release summary, then commit on dev:
   git add version.properties CHANGELOG.md
   git commit -m "chore(release): prepare v0.2.0"
   git push origin dev
   ```
2. Merge `dev` into `main`, tag, and push:
   ```powershell
   git checkout main
   git pull origin main
   git merge --no-ff dev -m "chore(release): v0.2.0"
   git tag -a v0.2.0 -m "Release v0.2.0"
   git push origin main --tags
   ```
3. Immediately start the next `dev` cycle so `dev` stays ahead of `main`:
   ```powershell
   git checkout dev
   ./scripts/bump-version.ps1 start-dev
   git add version.properties
   git commit -m "chore(version): start 0.2.1-dev.1"
   git push origin dev
   ```
