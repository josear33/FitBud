param(
    [switch]$SkipBuild
)

$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent $PSScriptRoot
$androidDir = Join-Path $repoRoot "android"
$apkPath = Join-Path $androidDir "app\build\outputs\apk\debug\app-debug.apk"
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "$env:LOCALAPPDATA\Android\Sdk" }
$adb = Join-Path $sdk "platform-tools\adb.exe"
$emulator = Join-Path $sdk "emulator\emulator.exe"

if (-not $SkipBuild) {
    Push-Location $androidDir
    try {
        & .\gradlew.bat :app:assembleDebug --no-daemon
        if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    } finally {
        Pop-Location
    }
}

$devices = & $adb devices
if ($devices -notmatch "emulator-\d+\s+device") {
    Write-Host "Starting emulator fitbud_api35..."
    Start-Process -FilePath $emulator -ArgumentList "-avd", "fitbud_api35", "-no-boot-anim"
    & $adb wait-for-device
    for ($i = 0; $i -lt 60; $i++) {
        $boot = (& $adb shell getprop sys.boot_completed 2>$null).Trim()
        if ($boot -eq "1") { break }
        Start-Sleep -Seconds 2
    }
}

Write-Host "Installing APK..."
& $adb install -r $apkPath
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

& $adb shell wm dismiss-keyguard
& $adb shell am start -W -S -n com.fitbud.app/.MainActivity
