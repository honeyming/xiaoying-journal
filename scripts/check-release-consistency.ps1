param(
    [string]$RepositoryRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path,
    [string]$Tag = "",
    [switch]$RequireTag,
    [switch]$CheckRemote,
    [switch]$RequireDraft
)

$ErrorActionPreference = "Stop"
$repo = (Resolve-Path -LiteralPath $RepositoryRoot).Path

function Normalize-Markdown([string]$Value) {
    return ($Value -replace "`r`n", "`n").Trim()
}

$buildFile = Get-Content -Raw (Join-Path $repo "build.gradle.kts")
$versionName = [regex]::Match(
    $buildFile,
    'versionName\s*=\s*"([^"]+)"'
).Groups[1].Value
$versionCode = [regex]::Match(
    $buildFile,
    "versionCode\s*=\s*(\d+)"
).Groups[1].Value
if ($versionName -notmatch '^\d+\.\d+\.\d+$') {
    throw "build.gradle.kts must use a semantic versionName."
}
if ($versionCode -notmatch '^\d+$') {
    throw "build.gradle.kts must use a numeric versionCode."
}

$readme = Get-Content -Raw (Join-Path $repo "README.md")
if ($readme -notmatch [regex]::Escape("$versionName ($versionCode)")) {
    throw "README version does not match build.gradle.kts."
}

$changelog = Get-Content -Raw (Join-Path $repo "CHANGELOG.md")
$headingPattern = "(?m)^##\s+$([regex]::Escape($versionName))\s+-\s+(\d{4}-\d{2}-\d{2})\s*$"
$heading = [regex]::Match($changelog, $headingPattern)
if (-not $heading.Success) {
    throw "CHANGELOG has no dated section for $versionName."
}
$firstHeading = [regex]::Match($changelog, "(?m)^##\s+([^\r\n]+)")
if ($firstHeading.Groups[1].Value.Trim() -notmatch "^$([regex]::Escape($versionName))\s+-") {
    throw "CHANGELOG must place the current version first."
}
$sectionStart = $heading.Index + $heading.Length
$nextSection = [regex]::Match(
    $changelog.Substring($sectionStart),
    "(?m)^##\s+"
)
$releaseNotes = if ($nextSection.Success) {
    $changelog.Substring($sectionStart, $nextSection.Index)
} else {
    $changelog.Substring($sectionStart)
}
$releaseNotes = (Normalize-Markdown $releaseNotes).Trim()
if ([string]::IsNullOrWhiteSpace($releaseNotes)) {
    throw "CHANGELOG current release notes are empty."
}

$expectedTag = if ($Tag.Trim()) { $Tag.Trim() } else { "v$versionName" }
$tagExists = $false
$tagOutput = & git -C $repo tag --list $expectedTag
if ($LASTEXITCODE -ne 0) {
    throw "Could not inspect local Git tags."
}
$tagExists = -not [string]::IsNullOrWhiteSpace(($tagOutput -join "").Trim())
if ($RequireTag -and -not $tagExists) {
    throw "Required Git tag $expectedTag does not exist."
}

$remoteRelease = $null
if ($CheckRemote) {
    $headers = @{
        Accept = "application/vnd.github+json"
        "User-Agent" = "ying-journal-release-consistency"
    }
    $uri = "https://api.github.com/repos/honeyming/xiaoying-journal/releases/tags/$expectedTag"
    try {
        $remoteRelease = Invoke-RestMethod -Uri $uri -Headers $headers
    } catch {
        throw "GitHub release $expectedTag is unavailable: $($_.Exception.Message)"
    }
    if ($remoteRelease.tag_name -ne $expectedTag) {
        throw "GitHub release tag does not match $expectedTag."
    }
    if ($RequireDraft -and -not $remoteRelease.draft) {
        throw "GitHub release $expectedTag must remain a draft."
    }
    if (
        (Normalize-Markdown $remoteRelease.body) -ne
        (Normalize-Markdown $releaseNotes)
    ) {
        throw "GitHub release notes do not match CHANGELOG.md."
    }
}

[PSCustomObject]@{
    Version = $versionName
    VersionCode = [int]$versionCode
    VersionLabel = "$versionName ($versionCode)"
    ReleaseDate = $heading.Groups[1].Value
    Tag = $expectedTag
    TagExists = $tagExists
    ReleaseNotes = $releaseNotes
    RemoteReleaseChecked = [bool]$remoteRelease
    RemoteDraft = if ($remoteRelease) { [bool]$remoteRelease.draft } else { $null }
}
