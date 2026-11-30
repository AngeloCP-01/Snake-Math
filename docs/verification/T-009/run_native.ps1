param(
    [string]$Serial = 'emulator-5554',
    [Parameter(Mandatory=$true)][ValidatePattern('^[a-z0-9-]+$')][string]$Receipt,
    [string]$Classes = '',
    [float]$FontScale = -1,
    [switch]$Install
)
$ErrorActionPreference = 'Stop'
function Adb([string[]]$Arguments) {
    $ErrorActionPreference = 'Continue'
    $result = & adb.exe -s $Serial @Arguments 2>&1
    if ($LASTEXITCODE -ne 0) { throw "ADB failed: $Arguments / $result" }
    $result -join "`n"
}
if ($Install) {
    Adb @('install','-r','app/build/outputs/apk/debug/app-debug.apk')
    Adb @('install','-r','app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk')
}
$original = Adb @('shell','settings','get','system','font_scale')
try {
    if ($FontScale -gt 0) { $null = Adb @('shell','settings','put','system','font_scale',"$FontScale") }
    $meta = [ordered]@{serial=$Serial; api=(Adb @('shell','getprop','ro.build.version.sdk')); fontScale=(Adb @('shell','settings','get','system','font_scale')); originalFontScale=$original; classes=$Classes; method='ADB AndroidJUnitRunner; existing Studio-visible emulator'}
    $meta | ConvertTo-Json | Set-Content -Encoding utf8 (Join-Path $PSScriptRoot "$Receipt.json")
    $arguments = @('shell','am','instrument','-w','-r')
    if ($Classes) { $arguments += @('-e','class',$Classes) }
    $arguments += 'com.acp.snakemath.test/androidx.test.runner.AndroidJUnitRunner'
    $result = Adb $arguments
    $result | Set-Content -Encoding utf8 (Join-Path $PSScriptRoot "$Receipt.log")
    $result.Split("`n") | Select-Object -Last 32
    if ($result -notmatch 'OK \(\d+ tests?\)' -or $result -match 'FAILURES!!!|Process crashed') { throw "Native tests failed; see $Receipt.log" }
} finally {
    if ($FontScale -gt 0) {
        if ($original.Trim() -eq 'null') { $null = Adb @('shell','settings','delete','system','font_scale') }
        else { $null = Adb @('shell','settings','put','system','font_scale',$original.Trim()) }
    }
}
