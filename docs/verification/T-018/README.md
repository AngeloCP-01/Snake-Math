# T-018 Classic wrap responsiveness

[Approved task](../../requirements/T-018-classic-wrap-responsiveness.md) · [Decision](../../decisions/DD-031-classic-wrap-responsiveness.md) · [Findings](findings.md)

The experiment replays one 96-move loop at four translations with a 32-cell snake. Each course starts with the preceding 31 cells and uses the existing 240 ms cadence. The engine and the host validate the crossed borders independently. Analysis matches by lap position after the first 32 commits and records the actual renderer copy count.

The [baseline receipt](receipts/baseline.json) identifies the verified snapshot of the checkout, pending changes, index and T-017 evidence. Ignored `local/` holds snapshots, the private phone binding, APK archives and raw Perfetto recordings.

## Reproduce the checks

```powershell
$dir = 'docs/verification/T-018'
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug :app:assembleRelease --console=plain
python -m unittest discover -s $dir -p 'test_*.py'
python "$dir/inspect_release.py" --archive --visit 1
python "$dir/qualify.py" --visit 1 --serial $api34 --run-id $freshId
python "$dir/qualify.py" --visit 1 --serial $api34 --run-id $freshInputId --ordinary-input
```

Use the API 34 emulator visible in Android Studio's Running Devices. The timed fixture uses reference mode and enables the debug aggregate only on the four matched routes. The native board probe verifies submission counts without taking screenshots. The API 34 trace check uses the reduced display setting if needed and verifies restoration.

The companion retains draw completion timestamps as primitive values in memory and writes them after replay stops. The host uses them only when the trace's BOOTTIME snapshots match the Android clock, the actual draw ID matches, and the draw has no confirmed presentation. An open slice without that proof still blocks operation attribution. [Android SystemClock](https://developer.android.com/reference/android/os/SystemClock) · [Perfetto clock synchronization](https://perfetto.dev/docs/concepts/clock-sync)

## Samsung diagnosis

The device writer requires a private SM-A366U binding and the matching API 34 and release receipts. It registers eight 80-second reference slots, charges active time to the visit ledger, and restores the two starting APKs and display settings. Keep the previous T-017 evidence and ledgers. Visit one is capped at 1,200 seconds with at least 180 seconds reserved for restoration. A second visit needs a supported diagnosis and its own qualified candidate pair.

```powershell
python "$dir/samsung.py" --visit 1
python "$dir/analyze.py" --visit 1
python "$dir/compare.py" --visit 1
```

For the [Vivo continuation](../../decisions/DD-032-t018-vivo-diagnosis.md), add `--device vivo` to the three physical commands. The same APK qualification applies. The Vivo evidence and time ledger are independent of the Samsung attempts.

The fresh Vivo diagnosis approved on December 15 uses `--device vivo --retry-series` on the writer, analyzer and comparator. Setup verifies the display is awake, and the matched-phase test can use the allotted setup time before the fixed capture and restoration reserves.

See [findings](findings.md) for the current qualification and device status.
