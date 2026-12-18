#!/usr/bin/env sh
set -eu
git config core.hooksPath .githooks
chmod +x .githooks/* scripts/*.sh 2>/dev/null || true
echo "Configured Git hooks path to .githooks"
