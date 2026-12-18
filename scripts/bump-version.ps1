param(
    [Parameter(Mandatory = $true, Position = 0)]
    [ValidateSet("build", "patch", "minor", "major", "release", "start-dev")]
    [string]$Part,
    [string]$PreRelease = "dev",
    [switch]$DryRun
)

$ErrorActionPreference = "Stop"
$RepoRoot = Split-Path -Parent $PSScriptRoot
$VersionFile = Join-Path $RepoRoot "version.properties"
$ChangelogFile = Join-Path $RepoRoot "CHANGELOG.md"

if (-not (Test-Path $VersionFile)) {
    throw "Missing version.properties at $VersionFile"
}

$props = @{}
foreach ($line in Get-Content $VersionFile) {
    $trimmed = $line.Trim()
    if ($trimmed -eq "" -or $trimmed.StartsWith("#")) { continue }
    $idx = $trimmed.IndexOf("=")
    if ($idx -gt 0) {
        $k = $trimmed.Substring(0, $idx).Trim()
        $v = $trimmed.Substring($idx + 1).Trim()
        $props[$k] = $v
    }
}

$major = [int]$props["VERSION_MAJOR"]
$minor = [int]$props["VERSION_MINOR"]
$patch = [int]$props["VERSION_PATCH"]
$build = [int]$props["VERSION_BUILD"]
$pre = [string]$props["VERSION_PRERELEASE"]
$code = [int]$props["VERSION_CODE"]

switch ($Part) {
    "build" {
        $build += 1
        if ([string]::IsNullOrWhiteSpace($pre)) { $pre = $PreRelease }
        $code += 1
    }
    "patch" {
        $patch += 1
        $build = 1
        $pre = $PreRelease
        $code += 1
    }
    "minor" {
        $minor += 1
        $patch = 0
        $build = 1
        $pre = $PreRelease
        $code += 1
    }
    "major" {
        $major += 1
        $minor = 0
        $patch = 0
        $build = 1
        $pre = $PreRelease
        $code += 1
    }
    "release" {
        $pre = ""
        $code += 1
    }
    "start-dev" {
        $patch += 1
        $build = 1
        $pre = $PreRelease
        $code += 1
    }
}

$versionName = if ([string]::IsNullOrWhiteSpace($pre)) {
    "$major.$minor.$patch"
} else {
    "$major.$minor.$patch-$pre.$build"
}

$newContent = @"
# Single source of truth for CalendarPlus versioning (SemVer 2.0.0)
# Never hardcode versionCode or versionName in app/build.gradle.kts.
# Bump via ./scripts/bump-version.ps1 (Windows) or ./scripts/bump-version.sh (POSIX).
VERSION_MAJOR=$major
VERSION_MINOR=$minor
VERSION_PATCH=$patch
VERSION_BUILD=$build
VERSION_PRERELEASE=$pre
VERSION_CODE=$code
"@

Write-Output "Next version: $versionName (versionCode=$code)"

if ($DryRun) {
    Write-Output "[DryRun] version.properties would be:"
    Write-Output $newContent
    exit 0
}

Set-Content -Path $VersionFile -Value $newContent -Encoding UTF8

if ($Part -eq "release" -and (Test-Path $ChangelogFile)) {
    $changelog = Get-Content $ChangelogFile -Raw
    $headerPattern = "## [$major.$minor.$patch]"
    if (-not $changelog.Contains($headerPattern)) {
        $today = Get-Date -Format "yyyy-MM-dd"
        $entry = "## [$major.$minor.$patch] - $today`r`n`r`n### Changed`r`n- Release $major.$minor.$patch`r`n`r`n"
        if ($changelog -match "## \[Unreleased\]\r?\n") {
            $changelog = $changelog -replace "(## \[Unreleased\]\r?\n)", "`$1`r`n$entry"
        } else {
            $changelog = "$entry$changelog"
        }
        Set-Content -Path $ChangelogFile -Value $changelog -Encoding UTF8
        Write-Output "Added changelog section $headerPattern to CHANGELOG.md"
    }
}
