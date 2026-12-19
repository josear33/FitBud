<#
.SYNOPSIS
    Validates FitBud SDD specifications, links, lifecycle rules, contracts, and fixtures.
.DESCRIPTION
    Enforces structural consistency across specs/, contracts/, verification/fixtures/,
    and android/feature/ 1:1 parity without requiring external runtimes.
#>
[CmdletBinding()]
param(
    [string]$RepoRoot = ""
)

if ([string]::IsNullOrWhiteSpace($RepoRoot)) {
    $scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
    $RepoRoot = (Resolve-Path (Join-Path $scriptDir "..\..")).Path
}

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

$script:Errors = New-Object System.Collections.Generic.List[string]
$script:Warnings = New-Object System.Collections.Generic.List[string]

function Add-ValidationError {
    param([string]$Message)
    $script:Errors.Add($Message)
}

function Add-ValidationWarning {
    param([string]$Message)
    $script:Warnings.Add($Message)
}

function Get-RelativePath {
    param([string]$FullPath)
    $normalizedRoot = $RepoRoot.TrimEnd('\', '/')
    if ($FullPath.StartsWith($normalizedRoot, [System.StringComparison]::OrdinalIgnoreCase)) {
        return $FullPath.Substring($normalizedRoot.Length).TrimStart('\', '/').Replace('\', '/')
    }
    return $FullPath.Replace('\', '/')
}

function Remove-CodeFences {
    param([string]$Content)
    return [System.Text.RegularExpressions.Regex]::Replace(
        $Content,
        '(?ms)^```.*?^```[ \t]*\r?\n?',
        ''
    )
}

function Get-HeaderValue {
    param(
        [string]$Content,
        [string]$FieldName
    )
    $pattern = "(?m)^-\s+\*\*$([regex]::Escape($FieldName)):\*\*\s*(.+)$"
    $match = [regex]::Match($Content, $pattern)
    if (-not $match.Success) {
        return $null
    }
    return $match.Groups[1].Value.Trim()
}

function Extract-BacktickToken {
    param([string]$RawValue)
    if ([string]::IsNullOrWhiteSpace($RawValue)) {
        return $null
    }
    $match = [regex]::Match($RawValue, '`([^`]+)`')
    if ($match.Success) {
        return $match.Groups[1].Value.Trim()
    }
    return ($RawValue -split '\s+')[0].Trim()
}

$specsRoot = Join-Path $RepoRoot "specs"
$templatesRoot = Join-Path $specsRoot "templates"
$indexFile = Join-Path $specsRoot "INDEX.md"
$contractsRoot = Join-Path $specsRoot "contracts"
$fixturesRoot = Join-Path $RepoRoot "verification\fixtures"

$validStatuses = @("Approved", "Accepted", "Superseded", "Draft", "Deprecated", "Todo", "In Progress", "Blocked", "Done", "Completed")
$versionRequiredPrefixes = @("CONST-", "ARCH-", "DOM-", "GLOSS-", "SPEC-", "PROTO-", "CONT-", "UI-")
$knownSchemaAliases = @("CONT-WEAR-001", "CONT-WEAR-002", "CONT-HIST-001", "CONT-AI-EXPORT-001", "CONT-GEMINI-001")

$specRecords = @{}
$supersededIds = New-Object 'System.Collections.Generic.HashSet[string]'
$mdFiles = Get-ChildItem -Path $specsRoot -Recurse -Filter "*.md" | Sort-Object FullName

# Pass 1: Header metadata, duplicate IDs, file:/// links, and version alignment
foreach ($file in $mdFiles) {
    $relPath = Get-RelativePath $file.FullName
    $content = [System.IO.File]::ReadAllText($file.FullName, [System.Text.Encoding]::UTF8)

    if ($content -match 'file:///') {
        Add-ValidationError "$relPath contains forbidden absolute 'file:///' link."
    }

    if ($file.FullName.StartsWith($templatesRoot, [System.StringComparison]::OrdinalIgnoreCase) -or
        ($file.FullName -eq $indexFile)) {
        continue
    }

    $idRaw = Get-HeaderValue -Content $content -FieldName "ID"
    $idToken = Extract-BacktickToken $idRaw
    if ([string]::IsNullOrWhiteSpace($idToken)) {
        Add-ValidationError "$relPath is missing required '- **ID:**' metadata header."
        continue
    }

    if ($specRecords.ContainsKey($idToken)) {
        Add-ValidationError "Duplicate spec ID '$idToken' in $relPath and $($specRecords[$idToken].RelPath)."
    }
    else {
        $specRecords[$idToken] = @{
            RelPath = $relPath
            FullPath = $file.FullName
            Status = $null
            Version = $null
        }
    }

    $statusRaw = Get-HeaderValue -Content $content -FieldName "Estado"
    $statusToken = Extract-BacktickToken $statusRaw
    if ([string]::IsNullOrWhiteSpace($statusToken) -or ($validStatuses -notcontains $statusToken)) {
        Add-ValidationError "$relPath ($idToken) has invalid or missing '- **Estado:**' ('$statusToken')."
    }
    else {
        $specRecords[$idToken].Status = $statusToken
        if ($statusToken -eq "Superseded") {
            [void]$supersededIds.Add($idToken)
            $replacedBy = Get-HeaderValue -Content $content -FieldName "Sustituido por"
            if ([string]::IsNullOrWhiteSpace($replacedBy)) {
                Add-ValidationError "$relPath ($idToken) is Superseded but missing '- **Sustituido por:**'."
            }
        }
    }

    $requiresVersion = $false
    foreach ($prefix in $versionRequiredPrefixes) {
        if ($idToken.StartsWith($prefix, [System.StringComparison]::OrdinalIgnoreCase)) {
            $requiresVersion = $true
            break
        }
    }

    $versionRaw = Get-HeaderValue -Content $content -FieldName "Versión"
    $versionToken = Extract-BacktickToken $versionRaw
    if ($requiresVersion -and [string]::IsNullOrWhiteSpace($versionToken)) {
        Add-ValidationError "$relPath ($idToken) requires '- **Versión:**' header."
    }
    $specRecords[$idToken].Version = $versionToken

    # Check H1 version consistency if H1 explicitly mentions (vX.Y.Z)
    $h1Match = [regex]::Match($content, '(?m)^#\s+(.+)$')
    if ($h1Match.Success -and (-not [string]::IsNullOrWhiteSpace($versionToken))) {
        $h1VersionMatch = [regex]::Match($h1Match.Groups[1].Value, '\(v(\d+\.\d+\.\d+)\)')
        if ($h1VersionMatch.Success) {
            $h1Ver = $h1VersionMatch.Groups[1].Value
            if ($h1Ver -ne $versionToken) {
                Add-ValidationError "$relPath ($idToken) has H1 version 'v$h1Ver' differing from header 'Versión: $versionToken'."
            }
        }
    }
}

# Pass 2: Relative Markdown links, unknown spec ID references, and stale links to Superseded specs
$linkPattern = [regex]'\[[^\]]+\]\(([^)]+)\)'
$idRefPattern = [regex]'\b((?:CONST|ARCH|DOM|GLOSS|SPEC|PROTO|CONT|UI|CHG|ADR|PLAN|TASK)-\d{4}|SPEC-BLE-IFIT-RES-\d{3}|CONT-HEVY-CSV-\d{3}|SYS-[A-Z0-9-]+)\b'

foreach ($file in $mdFiles) {
    $relPath = Get-RelativePath $file.FullName
    if ($file.FullName.StartsWith($templatesRoot, [System.StringComparison]::OrdinalIgnoreCase)) {
        continue
    }

    $rawContent = [System.IO.File]::ReadAllText($file.FullName, [System.Text.Encoding]::UTF8)
    $stripped = Remove-CodeFences -Content $rawContent
    $dirPath = $file.DirectoryName

    # Validate relative markdown links
    foreach ($m in $linkPattern.Matches($stripped)) {
        $target = $m.Groups[1].Value.Trim()
        if ($target.StartsWith("http://") -or $target.StartsWith("https://") -or
            $target.StartsWith("mailto:") -or $target.StartsWith("#")) {
            continue
        }

        $targetNoAnchor = ($target -split '#')[0]
        if ([string]::IsNullOrWhiteSpace($targetNoAnchor)) {
            continue
        }

        $resolved = Join-Path $dirPath $targetNoAnchor
        if (-not (Test-Path -LiteralPath $resolved)) {
            Add-ValidationError "$relPath has broken relative link target '$target'."
        }
    }

    # Check referenced IDs outside superseded/index docs line-by-line
    $currentId = Extract-BacktickToken (Get-HeaderValue -Content $rawContent -FieldName "ID")
    $currentStatus = Extract-BacktickToken (Get-HeaderValue -Content $rawContent -FieldName "Estado")
    $lines = $stripped -split "`r?`n"

    foreach ($line in $lines) {
        foreach ($m in $idRefPattern.Matches($line)) {
            $refId = $m.Groups[1].Value
            # Allow ADR-XXXX in prose placeholder examples? Only templates were skipped above.
            if (-not $specRecords.ContainsKey($refId) -and ($knownSchemaAliases -notcontains $refId)) {
                Add-ValidationError "$relPath references unknown spec ID '$refId'."
            }
            elseif ($supersededIds.Contains($refId) -and
                    ($refId -ne $currentId) -and
                    ($currentStatus -eq "Approved" -or $currentStatus -eq "Accepted") -and
                    ($file.FullName -ne $indexFile)) {
                # Active specs may mention superseded specs only when explicitly annotated as replaced/historical
                if ($line -notmatch '(?i)(sustituid|históric|absorbe|reemplaza|superseded|sustituye a)') {
                    Add-ValidationWarning "$relPath ($currentId) references Superseded ID '$refId' without replacement/historical annotation."
                }
            }
        }
    }
}

# Pass 3: Validate JSON schemas and deterministic JSON/CSV fixtures
$jsonFiles = @()
if (Test-Path $contractsRoot) {
    $jsonFiles += Get-ChildItem -Path $contractsRoot -Recurse -Filter "*.json"
}
if (Test-Path $fixturesRoot) {
    $jsonFiles += Get-ChildItem -Path $fixturesRoot -Recurse -Filter "*.json"
}

foreach ($jf in $jsonFiles) {
    $relJson = Get-RelativePath $jf.FullName
    try {
        $rawJson = [System.IO.File]::ReadAllText($jf.FullName, [System.Text.Encoding]::UTF8)
        $null = ConvertFrom-Json -InputObject $rawJson -ErrorAction Stop
    }
    catch {
        Add-ValidationError "$relJson is not valid JSON: $($_.Exception.Message)"
    }
}

# Structural contract checks for Google/AI/History fixtures
$aiExportFixture = Join-Path $fixturesRoot "google-integrations\ai-workout-export-sample.json"
if (Test-Path $aiExportFixture) {
    $aiObj = ConvertFrom-Json ([System.IO.File]::ReadAllText($aiExportFixture, [System.Text.Encoding]::UTF8))
    foreach ($reqField in @("schemaVersion", "exportedAtUtcMillis", "accountDisplayName", "totalSessions", "historyExportJson", "aiCoachPromptHint")) {
        if (-not ($aiObj.PSObject.Properties.Name -contains $reqField)) {
            Add-ValidationError "Fixture ai-workout-export-sample.json missing '$reqField'."
        }
    }
    if ($aiObj.schemaVersion -ne "fitbud.ai.workout.v1") {
        Add-ValidationError "Fixture ai-workout-export-sample.json invalid schemaVersion '$($aiObj.schemaVersion)'."
    }
    try {
        $histObj = ConvertFrom-Json $aiObj.historyExportJson -ErrorAction Stop
        if ($histObj.schemaVersion -ne 1 -or ($null -eq $histObj.sessions)) {
            Add-ValidationError "Fixture ai-workout-export-sample.json embedded historyExportJson invalid."
        }
    }
    catch {
        Add-ValidationError "Fixture ai-workout-export-sample.json historyExportJson parse error."
    }
}
else {
    Add-ValidationError "Missing required fixture: verification/fixtures/google-integrations/ai-workout-export-sample.json"
}

$geminiFixture = Join-Path $fixturesRoot "google-integrations\gemini-rowing-course-sample.json"
if (Test-Path $geminiFixture) {
    $gemObj = ConvertFrom-Json ([System.IO.File]::ReadAllText($geminiFixture, [System.Text.Encoding]::UTF8))
    if ([string]::IsNullOrWhiteSpace($gemObj.title) -or [string]::IsNullOrWhiteSpace($gemObj.description) -or $gemObj.blocks.Count -lt 1) {
        Add-ValidationError "Fixture gemini-rowing-course-sample.json missing required fields or blocks."
    }
    $fractionSum = 0.0
    foreach ($blk in $gemObj.blocks) {
        $fractionSum += [double]$blk.fraction
        foreach ($bf in @("label", "fraction", "normalizedIntensity", "minCadenceSpm", "maxCadenceSpm", "cueText")) {
            if (-not ($blk.PSObject.Properties.Name -contains $bf)) {
                Add-ValidationError "Fixture gemini-rowing-course-sample.json block missing '$bf'."
            }
        }
    }
    if ([Math]::Abs($fractionSum - 1.0) -gt 0.01) {
        Add-ValidationError "Fixture gemini-rowing-course-sample.json block fractions sum to $fractionSum (expected 1.0)."
    }
}
else {
    Add-ValidationError "Missing required fixture: verification/fixtures/google-integrations/gemini-rowing-course-sample.json"
}

$hevyEdgeCsv = Join-Path $fixturesRoot "hevy\hevy_workouts_edge_cases.csv"
if (Test-Path $hevyEdgeCsv) {
    $firstLine = ([System.IO.File]::ReadAllLines($hevyEdgeCsv, [System.Text.Encoding]::UTF8))[0].TrimStart([char]0xFEFF)
    $expectedHeader = "title,start_time,end_time,description,exercise_title,superset_id,exercise_notes,set_index,set_type,weight_kg,reps,distance_km,duration_seconds,rpe"
    if ($firstLine -ne $expectedHeader) {
        Add-ValidationError "Fixture hevy_workouts_edge_cases.csv header mismatch."
    }
}
else {
    Add-ValidationError "Missing required fixture: verification/fixtures/hevy/hevy_workouts_edge_cases.csv"
}

$wave1And3Fixture = Join-Path $fixturesRoot "domain-waves\plate-calculator-and-overload-vectors.json"
if (Test-Path $wave1And3Fixture) {
    $w1Obj = ConvertFrom-Json ([System.IO.File]::ReadAllText($wave1And3Fixture, [System.Text.Encoding]::UTF8))
    foreach ($sec in @("plateCalculatorCases", "warmupSetCases", "progressiveOverloadCases", "hiitPhaseCases", "muscleVolumeAndReadinessCases")) {
        if (-not ($w1Obj.PSObject.Properties.Name -contains $sec) -or $w1Obj.$sec.Count -lt 1) {
            Add-ValidationError "Fixture plate-calculator-and-overload-vectors.json missing or empty section '$sec'."
        }
    }
}
else {
    Add-ValidationError "Missing required fixture: verification/fixtures/domain-waves/plate-calculator-and-overload-vectors.json"
}

$wave2Fixture = Join-Path $fixturesRoot "domain-waves\ghost-pacer-and-ftp-vectors.json"
if (Test-Path $wave2Fixture) {
    $w2Obj = ConvertFrom-Json ([System.IO.File]::ReadAllText($wave2Fixture, [System.Text.Encoding]::UTF8))
    foreach ($sec in @("ghostPacerCases", "ftpZoneCases", "courseBuilderValidationCases")) {
        if (-not ($w2Obj.PSObject.Properties.Name -contains $sec) -or $w2Obj.$sec.Count -lt 1) {
            Add-ValidationError "Fixture ghost-pacer-and-ftp-vectors.json missing or empty section '$sec'."
        }
    }
}
else {
    Add-ValidationError "Missing required fixture: verification/fixtures/domain-waves/ghost-pacer-and-ftp-vectors.json"
}

$wearV2Fixture = Join-Path $fixturesRoot "wearos-pixel-watch\wearos-v2-interactive-vectors.json"
if (Test-Path $wearV2Fixture) {
    $w4Obj = ConvertFrom-Json ([System.IO.File]::ReadAllText($wearV2Fixture, [System.Text.Encoding]::UTF8))
    if ($w4Obj.schemaVersion -ne 2 -or $w4Obj.vectors.Count -lt 4) {
        Add-ValidationError "Fixture wearos-v2-interactive-vectors.json must define schemaVersion=2 and >= 4 vectors."
    }
}
else {
    Add-ValidationError "Missing required fixture: verification/fixtures/wearos-pixel-watch/wearos-v2-interactive-vectors.json"
}

# Pass 4: 1:1 parity between specs/features/<feature> and android/feature/<feature>
$specFeatureDirs = Get-ChildItem -Path (Join-Path $specsRoot "features") -Directory | Select-Object -ExpandProperty Name | Sort-Object
$androidFeatureDirs = Get-ChildItem -Path (Join-Path $RepoRoot "android\feature") -Directory | Select-Object -ExpandProperty Name | Sort-Object

foreach ($sf in $specFeatureDirs) {
    if ($androidFeatureDirs -notcontains $sf) {
        Add-ValidationError "Spec feature 'specs/features/$sf' has no matching module 'android/feature/$sf'."
    }
}
foreach ($af in $androidFeatureDirs) {
    if ($specFeatureDirs -notcontains $af) {
        Add-ValidationError "Android feature module 'android/feature/$af' has no matching spec 'specs/features/$af'."
    }
}

Write-Output "=== FitBud Spec Validator ==="
Write-Output ("Specs indexed: {0} | Warnings: {1} | Errors: {2}" -f $specRecords.Count, $script:Warnings.Count, $script:Errors.Count)

if ($script:Warnings.Count -gt 0) {
    Write-Output ""
    Write-Output "Warnings:"
    foreach ($w in $script:Warnings) {
        Write-Output "  [WARN] $w"
    }
}

if ($script:Errors.Count -gt 0) {
    Write-Output ""
    Write-Output "Errors:"
    foreach ($e in $script:Errors) {
        Write-Output "  [ERROR] $e"
    }
    exit 1
}

Write-Output "All FitBud specifications, links, contracts, fixtures, and module parity checks passed."
exit 0
