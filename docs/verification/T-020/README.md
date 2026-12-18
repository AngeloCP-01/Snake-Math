# T-020 Classic Canvas mesh verification

[Approved task](../../requirements/T-020-classic-canvas-mesh.md) · [Decision](../../decisions/DD-034-classic-canvas-mesh.md) · [Findings](findings.md)

The debug build accepts `smRendererMode=canvas_mesh` and a valid `smRunId` on a Classic launch. The board checks the actual drawing Canvas for hardware support on API 29 or newer. Trace captures verify the effective renderer. Physical-device testing is paused.

## Local checks

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug :app:assembleRelease --console=plain
$dir = 'docs/verification/T-020'
python -m unittest discover -s $dir -p 'test_*.py'
python "$dir/inspect_release.py"
```

The [baseline revision](receipts/baseline-head.txt), [working status](receipts/baseline-status.txt) and [input hashes](receipts/baseline-inputs.sha256) identify the pending T-018 and T-019 checkout. Ignored `local/` holds the original working and staged patches, build logs, emulator traces, screenshots before review and failure details.

## Matched emulator series

Start Pixel 6 Pro API 34 in Android Studio and confirm it appears in Running Devices before the phone run. Stop it through Studio before launching Pixel Tablet API 36. The selected emulator must be the only active emulator. Both captures use the same tested APK pair. The capture records the API, native resolution, active display rate and SurfaceFlinger period and graphics renderer.

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest --console=plain
python "$dir/compare.py" --profile phone --capture --studio-visible
# Repeat the connected suite with only the Studio-visible tablet.
.\gradlew.bat :app:connectedDebugAndroidTest --console=plain
python "$dir/compare.py" --profile tablet --capture --studio-visible
python "$dir/compare.py" --report
```

The runner validates a 32-cell snake over one warm-up lap and two measured laps on each placement. Capture order reverses in the second repeat. Each attempt uses a fresh run ID, stops within its capture budget, and records failures under `local/`. No display settings are changed. The release receipt binds both debug APKs to their verified bytes. The queries link app frame tokens to SurfaceFlinger presentations and owner events to the checked route. The report includes gaps between presentations and gaps between changed poses. Low coverage prevents acceptance and long stalls remain visible when a work marker is missing.

The screen and submission checks run separately from timed captures. The four-copy test writes matched native PNGs and an 8× difference image to the debug app’s `files/t020/visual/` directory. Publish only reviewed, sanitized files in `receipts/`. See the [trace publication rules](../../trace/README.md#public-verification-records).
