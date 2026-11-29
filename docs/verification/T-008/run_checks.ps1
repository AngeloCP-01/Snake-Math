param(
    [ValidateSet('baseline','jvm','inputs','geometry','head','canvas','viewer','inspection','regressions','connected','release','final','complete')]
    [string]$Check = 'final',
    [ValidatePattern('^[a-z0-9-]+$')][string]$Receipt = 'run',
    [string]$Serial = 'emulator-5554'
)
$ErrorActionPreference = 'Stop'
$env:JAVA_HOME = 'C:/Program Files/Android/Android Studio/jbr'
$env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android/Sdk'
$env:GRADLE_USER_HOME = Join-Path $env:TEMP 'snake-math-t001-20261121/gradle-user-home'
$env:ANDROID_SERIAL = $Serial
[string[]]$gradleTasks = switch ($Check) {
    'baseline' { ':app:assembleDebug'; ':app:testDebugUnitTest'; ':app:lintDebug' }
    'jvm' { ':app:testDebugUnitTest' }
    'inputs' { ':app:testDebugUnitTest'; '--tests'; '*BoardGeometryTest'; '--tests'; '*RenderHistoryTest'; '--tests'; '*ClassicRenderAdapterTest' }
    'geometry' { ':app:testDebugUnitTest'; '--tests'; '*SnakeGeometryTest'; '--tests'; '*SnakeBodySectionsTest' }
    'head' { ':app:connectedDebugAndroidTest'; '-Pandroid.testInstrumentationRunnerArguments.class=com.acp.snakemath.core.ui.drawing.PreparedSnakeHeadTest' }
    'canvas' { ':app:connectedDebugAndroidTest'; '-Pandroid.testInstrumentationRunnerArguments.class=com.acp.snakemath.core.ui.drawing.GameBoardTest' }
    'viewer' { ':app:testDebugUnitTest'; '--tests'; '*InspectionScenesTest'; '--tests'; '*InspectionPlaybackTest' }
    'inspection' { ':app:connectedDebugAndroidTest'; '-Pandroid.testInstrumentationRunnerArguments.class=com.acp.snakemath.debug.renderer.RendererInspectionTest' }
    'regressions' { ':app:testDebugUnitTest'; '--tests'; '*InspectionScenesTest'; ':app:connectedDebugAndroidTest'; '-Pandroid.testInstrumentationRunnerArguments.class=com.acp.snakemath.core.ui.drawing.GameBoardTest'; '--continue' }
    'connected' { ':app:connectedDebugAndroidTest' }
    'release' { ':app:assembleRelease' }
    'final' { ':app:assembleDebug'; ':app:assembleDebugAndroidTest'; ':app:testDebugUnitTest'; ':app:lintDebug' }
    'complete' { ':app:assembleDebug'; ':app:assembleDebugAndroidTest'; ':app:testDebugUnitTest'; ':app:lintDebug'; ':app:assembleRelease'; ':app:connectedDebugAndroidTest' }
}
$receiptPath = Join-Path $PSScriptRoot "$Receipt.log"
$ErrorActionPreference = 'Continue' # Compiler stderr is evidence, not a PowerShell exception.
& ./gradlew.bat @gradleTasks --offline --console=plain --no-daemon *> $receiptPath
$checkExit = $LASTEXITCODE
$ErrorActionPreference = 'Stop'
if ($checkExit -eq 0) {
    $reportDir = Join-Path $PSScriptRoot "reports/$Receipt"
    New-Item -ItemType Directory -Force -Path $reportDir | Out-Null
    $reportRoot = if ($Check -in @('head','canvas','inspection','connected')) {
        'app/build/outputs/androidTest-results/connected/debug'
    } else { 'app/build/test-results/testDebugUnitTest' }
    Get-ChildItem -LiteralPath $reportRoot -Filter 'TEST-*.xml' -ErrorAction SilentlyContinue |
        ForEach-Object { Copy-Item -LiteralPath $_.FullName -Destination $reportDir }
    if ($Check -eq 'complete') {
        $nativeReportDir = Join-Path $PSScriptRoot "reports/$Receipt-native"
        New-Item -ItemType Directory -Force -Path $nativeReportDir | Out-Null
        Get-ChildItem -LiteralPath 'app/build/outputs/androidTest-results/connected/debug' -Filter 'TEST-*.xml' |
            ForEach-Object { Copy-Item -LiteralPath $_.FullName -Destination $nativeReportDir }
    }
}
Get-Content -LiteralPath $receiptPath -Tail 65
exit $checkExit
