param(
    [Parameter(Mandatory = $true)][string]$Ref,
    [Parameter(Mandatory = $true)][string]$Actual,
    [double]$Threshold = 82.0,
    [double]$CropTop = 0.15,
    [double]$CropBottom = 0.275,
    [double]$CropLeft = 0.0,
    [string]$OutJson = "tools\visual_verifier\visual_report.json",
    [string]$OutDiff = "tools\visual_verifier\visual_diff.png"
)

$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent $PSScriptRoot
$pyScript = Join-Path $PSScriptRoot "verify_3d_scene.py"
$javaScript = Join-Path $PSScriptRoot "visual_verifier\Verify3DScene.java"

$refPath = (Resolve-Path $Ref).Path
$actPath = (Resolve-Path $Actual).Path
$outJsonFull = if ([System.IO.Path]::IsPathRooted($OutJson)) { $OutJson } else { Join-Path $repoRoot $OutJson }
$outDiffFull = if ([System.IO.Path]::IsPathRooted($OutDiff)) { $OutDiff } else { Join-Path $repoRoot $OutDiff }

$usePython = $false
$pyCmd = Get-Command python -ErrorAction SilentlyContinue
if ($pyCmd -and $pyCmd.Source -notmatch "WindowsApps") {
    & python -c "import PIL, numpy" 2>$null
    if ($LASTEXITCODE -eq 0) { $usePython = $true }
}

if ($usePython) {
    & python $pyScript --ref $refPath --actual $actPath --threshold $Threshold `
        --crop-top $CropTop --crop-bottom $CropBottom --crop-left $CropLeft `
        --out-json $outJsonFull --out-diff $outDiffFull
    exit $LASTEXITCODE
} else {
    $inv = [System.Globalization.CultureInfo]::InvariantCulture
    & java $javaScript $refPath $actPath `
        $Threshold.ToString($inv) $CropTop.ToString($inv) $CropBottom.ToString($inv) $CropLeft.ToString($inv) `
        $outJsonFull $outDiffFull
    exit $LASTEXITCODE
}
