# Runs the Espresso UI tests on the running emulator.
# Before: XAMPP MySQL, reset-test-db.ps1, start-test-api.ps1 (in another window), emulator started.
$ErrorActionPreference = 'Stop'
Set-Location "$PSScriptRoot\.."
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb reverse tcp:8081 tcp:8081                       # the emulator reaches the PC's port 8081 as localhost:8081
foreach ($s in 'window_animation_scale','transition_animation_scale','animator_duration_scale') {
    & $adb shell settings put global $s 0              # animations off: stable tests
}
.\gradlew.bat connectedDebugAndroidTest
Write-Host 'Report: app\build\reports\androidTests\connected\debug\index.html'
