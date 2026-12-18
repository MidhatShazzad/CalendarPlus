---
name: release-to-main
description: >-
  Promote a verified, production-ready dev branch to main with release versioning,
  changelog validation, git tagging, and dev bump. Use only when releasing a milestone.
---

# Release `dev` to `main` Workflow

Use this workflow ONLY when all automated checks and manual device tests pass on `dev`.

## Steps

1. **Pre-release verification on `dev`:**
   - Confirm working tree is clean (`git status -sb`).
   - Confirm [docs/FEATURES.md](../../docs/FEATURES.md), [docs/MANUAL_TESTS.md](../../docs/MANUAL_TESTS.md), and [README.md](../../README.md) are accurate.
   - Run full verification:
     `./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease`
     and `./gradlew connectedDebugAndroidTest` (when a device/emulator is attached).
2. **Finalize release version on `dev`:**
   - Run `./scripts/bump-version.ps1 release` (or `./scripts/bump-version.sh release`) so `VERSION_PRERELEASE` is empty.
   - Fill in `CHANGELOG.md` under `## [X.Y.Z] - YYYY-MM-DD` with accurate Added/Fixed/Changed notes.
   - Commit on `dev`: `chore(release): prepare vX.Y.Z` and push `origin dev`.
3. **Merge `dev` into `main`:**
   - `git checkout main`
   - `git pull origin main`
   - `git merge --no-ff dev -m "chore(release): vX.Y.Z"`
   - `git tag -a "vX.Y.Z" -m "Release vX.Y.Z"`
   - `git push origin main --tags`
4. **Resume development on `dev`:**
   - `git checkout dev`
   - `./scripts/bump-version.ps1 start-dev`
   - `git commit -am "chore(version): start X.Y.(Z+1)-dev.1"`
   - `git push origin dev`
