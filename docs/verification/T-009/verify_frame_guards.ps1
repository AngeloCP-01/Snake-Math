# Test-only mutation experiment. Always restores the source byte-for-byte.
$ErrorActionPreference = 'Stop'
$route = (Resolve-Path 'app/src/main/java/com/acp/snakemath/feature/game/ClassicGameRoute.kt').Path
$backup = Join-Path $PWD '.superpowers/sdd/T-009-playable-classic-gameplay/route-before-frame-mutation.kt'
Copy-Item -LiteralPath $route -Destination $backup
$before = (Get-FileHash -LiteralPath $route).Hash
try {
    $original = [IO.File]::ReadAllText($route)
    $mutated = $original.Replace('ClassicGameScreen(state, fraction,','ClassicGameScreen(state.copy(firstInterval = false), fraction,')
    $mutated = $mutated.Replace('val fraction = remember(progress) { { progress.floatValue } }',
        'val fraction = remember(progress) { { interval.copy(startedAtMillis = 0L).fractionAt(viewModel.currentTimeMillis()) } }')
    if ($mutated -eq $original) { throw 'Expected route seams not found; no mutation was made' }
    [IO.File]::WriteAllText($route,$mutated)
    $ErrorActionPreference = 'Continue'
    & ./gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest --offline --console=plain *> (Join-Path $PSScriptRoot 'frame-mutation-build.log')
    $buildExit = $LASTEXITCODE
    $ErrorActionPreference = 'Stop'
    if ($buildExit -ne 0) { throw 'Mutation build did not compile; not valid RED evidence' }
    $observed = $false
    try {
        & "$PSScriptRoot/run_native.ps1" -Install -Receipt frame-guards-red -Classes 'com.acp.snakemath.feature.classic.ClassicGameLifecycleTest#firstPerpendicularHeadingDrawsImmediatelyAtEarlyPhase,com.acp.snakemath.feature.classic.ClassicGameLifecycleTest#committedPoseDrawsAgainstItsOwnNewInterval'
    } catch {
        $result = Get-Content -Raw -LiteralPath (Join-Path $PSScriptRoot 'frame-guards-red.log')
        if ($result -notmatch 'Tests run: 2,\s+Failures: 2' -or $result -notmatch 'phase 0.05' -or $result -notmatch 'phase 0.1') { throw }
        $observed = $true
        Write-Output 'Expected RED: first-heading and interval-anchor mutations each failed the corresponding pixel comparison.'
    }
    if (!$observed) { throw 'Mutation tests did not both fail as expected' }
} finally {
    Copy-Item -LiteralPath $backup -Destination $route
    $after = (Get-FileHash -LiteralPath $route).Hash
    [pscustomobject]@{before=$before;after=$after;restored=($before -eq $after)} |
        ConvertTo-Json | Set-Content -Encoding utf8 (Join-Path $PSScriptRoot 'frame-mutation-restoration.json')
    if ($before -ne $after) { throw 'Source restoration hash mismatch' }
}
