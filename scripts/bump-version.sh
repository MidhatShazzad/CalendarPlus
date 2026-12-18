#!/usr/bin/env sh
set -eu

if [ "$#" -lt 1 ]; then
  echo "Usage: $0 <build|patch|minor|major|release|start-dev> [--dry-run]" >&2
  exit 1
fi

PART="$1"
DRY_RUN="0"
if [ "${2:-}" = "--dry-run" ]; then
  DRY_RUN="1"
fi

REPO_ROOT="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
VERSION_FILE="$REPO_ROOT/version.properties"

if [ ! -f "$VERSION_FILE" ]; then
  echo "Missing version.properties at $VERSION_FILE" >&2
  exit 1
fi

# shellcheck disable=SC1090
. "$VERSION_FILE"

MAJOR="$VERSION_MAJOR"
MINOR="$VERSION_MINOR"
PATCH="$VERSION_PATCH"
BUILD="$VERSION_BUILD"
PRE="${VERSION_PRERELEASE:-}"
CODE="$VERSION_CODE"

case "$PART" in
  build)
    BUILD=$((BUILD + 1))
    [ -z "$PRE" ] && PRE="dev"
    CODE=$((CODE + 1))
    ;;
  patch)
    PATCH=$((PATCH + 1))
    BUILD=1
    PRE="dev"
    CODE=$((CODE + 1))
    ;;
  minor)
    MINOR=$((MINOR + 1))
    PATCH=0
    BUILD=1
    PRE="dev"
    CODE=$((CODE + 1))
    ;;
  major)
    MAJOR=$((MAJOR + 1))
    MINOR=0
    PATCH=0
    BUILD=1
    PRE="dev"
    CODE=$((CODE + 1))
    ;;
  release)
    PRE=""
    CODE=$((CODE + 1))
    ;;
  start-dev)
    PATCH=$((PATCH + 1))
    BUILD=1
    PRE="dev"
    CODE=$((CODE + 1))
    ;;
  *)
    echo "Unknown part: $PART" >&2
    exit 1
    ;;
esac

if [ -z "$PRE" ]; then
  VERSION_NAME="$MAJOR.$MINOR.$PATCH"
else
  VERSION_NAME="$MAJOR.$MINOR.$PATCH-$PRE.$BUILD"
fi

echo "Next version: $VERSION_NAME (versionCode=$CODE)"

if [ "$DRY_RUN" = "1" ]; then
  exit 0
fi

cat > "$VERSION_FILE" <<EOF
# Single source of truth for CalendarPlus versioning (SemVer 2.0.0)
# Never hardcode versionCode or versionName in app/build.gradle.kts.
# Bump via ./scripts/bump-version.ps1 (Windows) or ./scripts/bump-version.sh (POSIX).
VERSION_MAJOR=$MAJOR
VERSION_MINOR=$MINOR
VERSION_PATCH=$PATCH
VERSION_BUILD=$BUILD
VERSION_PRERELEASE=$PRE
VERSION_CODE=$CODE
EOF
