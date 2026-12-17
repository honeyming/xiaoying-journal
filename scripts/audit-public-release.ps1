param(
    [Parameter(Mandatory = $true)]
    [string]$RepositoryRoot,
    [string]$Apk = "",
    [string]$ForbiddenValuesFile = "",
    [string]$OutputPath = "",
    [string[]]$AllowedApkEntries = @("assets/journal-dictionary.sqlite"),
    [switch]$Json
)

$ErrorActionPreference = "Stop"
$repo = (Resolve-Path -LiteralPath $RepositoryRoot).Path
$findings = New-Object System.Collections.ArrayList

function Add-Finding {
    param(
        [string]$Scope,
        [string]$Category,
        [string]$Path,
        [int]$Line,
        [string]$Detail
    )
    $script:findings.Add([PSCustomObject]@{
        Scope = $Scope
        Category = $Category
        Path = $Path
        Line = $Line
        Detail = $Detail
    }) | Out-Null
}

function Read-PrivateValues {
    param([string]$Path)
    $values = @()
    if ([string]::IsNullOrWhiteSpace($Path)) {
        return $values
    }
    if (-not (Test-Path -LiteralPath $Path)) {
        throw "Forbidden values file not found: $Path"
    }
    $index = 0
    foreach ($raw in Get-Content -LiteralPath $Path -Encoding UTF8) {
        $line = $raw.Trim()
        if (-not $line -or $line.StartsWith("#")) {
            continue
        }
        $index += 1
        if ($line.Contains("|")) {
            $parts = $line.Split("|", 2)
            $label = $parts[0].Trim()
            $value = $parts[1]
        } else {
            $label = "private-value-$index"
            $value = $line
        }
        if (-not [string]::IsNullOrWhiteSpace($value)) {
            $values += [PSCustomObject]@{
                Label = $label
                Value = $value
            }
        }
    }
    return $values
}

function Test-TextBytes {
    param([byte[]]$Bytes)
    $limit = [Math]::Min($Bytes.Length, 4096)
    for ($i = 0; $i -lt $limit; $i += 1) {
        if ($Bytes[$i] -eq 0) {
            return $false
        }
    }
    return $true
}

function Find-FirstLine {
    param(
        [string]$Text,
        [int]$Index
    )
    if ($Index -le 0) {
        return 1
    }
    return ($Text.Substring(0, $Index).Split("`n").Count)
}

if (-not (Test-Path -LiteralPath (Join-Path $repo ".git"))) {
    throw "Repository root is not a Git checkout: $repo"
}

$privateValues = @(Read-PrivateValues -Path $ForbiddenValuesFile)
$tracked = @(& git -C $repo ls-files)
if ($LASTEXITCODE -ne 0) {
    throw "Could not list tracked files."
}

$forbiddenFilenamePatterns = @(
    @{ Name = "environment-file"; Pattern = '(^|/)\.env$|(^|/)\.env\.(?!example$)' },
    @{ Name = "signing-material"; Pattern = '\.(jks|keystore|p12)$|(^|/)(keystore|signing)\.properties$' },
    @{ Name = "journal-user-data"; Pattern = '(^|/)(journal-post-metadata|journal-editor-drafts|journal-mood-checkins|journal-local-entry-metadata|journal-capture-inbox|journal-media-holds|journal-calendar-events|journal-agent-drafts|journal-ai-conversations|journal-manual-tasks|journal-writing-prompts|memories)\.json$' },
    @{ Name = "database-or-backup"; Pattern = '\.(db|sqlite|sqlite3|sqlite3-wal|sqlite3-shm|part|bak)$|(^|/)(captures|release-backups)/' }
)

$secretPatterns = @(
    @{ Name = "private-key-block"; Regex = '-----BEGIN ([A-Z0-9 ]+ )?PRIVATE KEY-----' },
    @{ Name = "github-token"; Regex = '\b(gh[pousr]_[A-Za-z0-9]{30,}|github_pat_[A-Za-z0-9_]{20,})\b' },
    @{ Name = "openai-style-key"; Regex = '\bsk-[A-Za-z0-9_-]{20,}\b' },
    @{ Name = "aws-access-key"; Regex = '\bAKIA[0-9A-Z]{16}\b' },
    @{ Name = "telegram-bot-token"; Regex = '\b[0-9]{8,10}:[A-Za-z0-9_-]{35}\b' },
    @{ Name = "slack-token"; Regex = '\bxox[baprs]-[A-Za-z0-9-]{20,}\b' },
    @{ Name = "local-user-path"; Regex = '[A-Za-z]:\\Users\\[^\\\s"'']+\\|(^|[\s("''])/(home|Users)/[A-Za-z0-9._-]+/' }
)

foreach ($relative in $tracked) {
    $normalized = $relative.Replace("\", "/")
    foreach ($rule in $forbiddenFilenamePatterns) {
        if ($normalized -match $rule.Pattern) {
            Add-Finding "tracked" "forbidden-file" $normalized 0 $rule.Name
        }
    }

    $absolute = Join-Path $repo $relative
    if (-not (Test-Path -LiteralPath $absolute -PathType Leaf)) {
        continue
    }
    $item = [IO.FileInfo]::new($absolute)
    if (-not $item.Exists) {
        continue
    }
    if ($item.Length -gt 6MB) {
        continue
    }
    $bytes = [IO.File]::ReadAllBytes($absolute)
    if (-not (Test-TextBytes $bytes)) {
        continue
    }
    $text = [Text.Encoding]::UTF8.GetString($bytes)

    foreach ($rule in $secretPatterns) {
        $match = [regex]::Match(
            $text,
            $rule.Regex,
            [Text.RegularExpressions.RegexOptions]::IgnoreCase
        )
        if ($match.Success) {
            $line = Find-FirstLine -Text $text -Index $match.Index
            Add-Finding "tracked" "secret-or-path" $normalized $line $rule.Name
        }
    }

    foreach ($private in $privateValues) {
        $index = $text.IndexOf(
            $private.Value,
            [StringComparison]::OrdinalIgnoreCase
        )
        if ($index -ge 0) {
            $line = Find-FirstLine -Text $text -Index $index
            Add-Finding "tracked" "private-value" $normalized $line $private.Label
        }
    }
}

if (-not [string]::IsNullOrWhiteSpace($Apk)) {
    $resolvedApk = (Resolve-Path -LiteralPath $Apk).Path
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $zip = [IO.Compression.ZipFile]::OpenRead($resolvedApk)
    try {
        foreach ($entry in $zip.Entries) {
            $name = $entry.FullName.Replace("\", "/")
            if ($name.EndsWith("/")) {
                continue
            }
            $allowedEntry = $AllowedApkEntries -contains $name
            if (-not $allowedEntry) {
                foreach ($rule in $forbiddenFilenamePatterns) {
                    if ($name -match $rule.Pattern) {
                        Add-Finding "apk" "forbidden-file" $name 0 $rule.Name
                    }
                }
            }
            foreach ($private in $privateValues) {
                if ($name.IndexOf(
                    $private.Value,
                    [StringComparison]::OrdinalIgnoreCase
                ) -ge 0) {
                    Add-Finding "apk" "private-value-name" $name 0 $private.Label
                }
            }

            $ext = [IO.Path]::GetExtension($name).ToLowerInvariant()
            $isTextEntry = $name.StartsWith("assets/") -and
                $entry.Length -le 6MB -and
                $ext -in @(".html", ".js", ".css", ".json", ".txt", ".md", ".xml", ".properties")
            if (-not $isTextEntry) {
                continue
            }
            $stream = $entry.Open()
            $memory = New-Object IO.MemoryStream
            try {
                $stream.CopyTo($memory)
                $bytes = $memory.ToArray()
            } finally {
                $memory.Dispose()
                $stream.Dispose()
            }
            if (-not (Test-TextBytes $bytes)) {
                continue
            }
            $text = [Text.Encoding]::UTF8.GetString($bytes)
            foreach ($rule in $secretPatterns) {
                if ([regex]::IsMatch(
                    $text,
                    $rule.Regex,
                    [Text.RegularExpressions.RegexOptions]::IgnoreCase
                )) {
                    Add-Finding "apk" "secret-or-path" $name 0 $rule.Name
                }
            }
            foreach ($private in $privateValues) {
                if ($text.IndexOf(
                    $private.Value,
                    [StringComparison]::OrdinalIgnoreCase
                ) -ge 0) {
                    Add-Finding "apk" "private-value" $name 0 $private.Label
                }
            }
        }
    } finally {
        $zip.Dispose()
    }
}

$summary = [PSCustomObject]@{
    Repository = $repo
    TrackedFiles = $tracked.Count
    Apk = if ([string]::IsNullOrWhiteSpace($Apk)) { $null } else { (Resolve-Path -LiteralPath $Apk).Path }
    Findings = $findings.Count
    FindingsByCategory = @($findings | Group-Object Category | ForEach-Object {
        [PSCustomObject]@{ Category = $_.Name; Count = $_.Count }
    })
    FindingsByScope = @($findings | Group-Object Scope | ForEach-Object {
        [PSCustomObject]@{ Scope = $_.Name; Count = $_.Count }
    })
}

$report = [PSCustomObject]@{
    Summary = $summary
    Items = @($findings)
}

if (-not [string]::IsNullOrWhiteSpace($OutputPath)) {
    $outputFull = [IO.Path]::GetFullPath($OutputPath)
    $outputDir = Split-Path -Parent $outputFull
    if ($outputDir -and -not (Test-Path -LiteralPath $outputDir)) {
        New-Item -ItemType Directory -Path $outputDir -Force | Out-Null
    }
    [IO.File]::WriteAllText(
        $outputFull,
        ($report | ConvertTo-Json -Depth 6) + "`n",
        [Text.UTF8Encoding]::new($false)
    )
}

if ($Json) {
    $report | ConvertTo-Json -Depth 6
} else {
    $summary | Format-List
    if ($findings.Count -gt 0) {
        $findings | Select-Object -First 200 | Format-Table -AutoSize
        if ($findings.Count -gt 200) {
            Write-Output ("... " + ($findings.Count - 200) + " more finding(s). Use -Json or -OutputPath for the full report.")
        }
    }
}

if ($findings.Count -gt 0) {
    exit 1
}
exit 0
