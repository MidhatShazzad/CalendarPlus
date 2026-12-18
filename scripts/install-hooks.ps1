$ErrorActionPreference = "Stop"
git config core.hooksPath .githooks
Write-Output "Configured Git hooks path to .githooks"
