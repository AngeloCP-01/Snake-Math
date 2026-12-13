# T-017 · Classic shading and responsiveness

[Approved task](../../requirements/T-017-vivo-shading-and-responsiveness.md) · [Decision](../../decisions/DD-029-vivo-shading-and-responsiveness.md) · [Findings](findings.md)

## Reproduction

Use the project root, Python 3.12, the project Gradle wrapper and ADB. Keep the existing pending checkout. The [baseline](receipts/baseline.json) hashes a byte snapshot, pending patch, Git status and index listing in ignored `local/baseline/`. The T-016 baseline ZIP contains the original 138 T-015 build inputs. Six were superseded by T-016. Its 141 inputs matched the starting files. The global Git ignore file was inaccessible from the sandbox.

The selected APKs are archived by content hash under `local/apk/`. The [identity receipt](receipts/apk-identities.json) covers the [input manifest](receipts/build-inputs.sha256), debug, companion and unsigned release outputs. Rebuilding requires new identities and a fresh API 34 qualification before use. [Release inspection](receipts/release-isolation.json) checks the archived APKs and both positive controls.

```powershell
$dir = 'docs/verification/T-017'
.\gradlew.bat :app:testDebugUnitTest --tests '*ShadingVisibilityTest' --console=plain
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug :app:assembleRelease --console=plain
python -m unittest discover -s $dir -p 'test_*.py'
python "$dir/inspect_release.py"
python "$dir/qualify.py" --serial $api34 --run-id $freshId
```

Use a Studio-visible API 34 emulator. Dev confirmed visibility for emulator-5554 in this session. Choose a fresh alphanumeric prefix of at most 24 characters. The suite checks exact method results for four classes. It runs both opt-in methods without an ID and expects two assumption skips. It then runs only `verifyCorrectedShadingParity` with the ID. The comparator writes board PNGs and masks before its final assertion. The host checks all hashes, draw counts, pose records, group decisions, previous-board controls and the exact comparison graph against T-016's pinned course. The T-016 boards supply pose metadata only. Pixel equality comes from original same-device bitmaps, their enumerated differences and PNG round trips.

The next checks are 30-second reference and corrected replays and an ordinary launch with emulator-only gestures. Shading probes and screenshots stay off throughout timing. The tools reuse T-015 SQL, trace configuration, T-012 health SQL and the hash-checked T-014 Windows Trace Processor. The replay fixture continues to use `files/t014/<runId>`. T-017 comparison files use `files/t017/<runId>/`. Every attempt has a distinct ID.

## Samsung manual play

The [Samsung comparison](samsung-findings.md) used the qualified debug app and test companion. Both remain installed at Dev’s request. A fresh launch from the icon uses reference. To try corrected on the same connected phone, finish any current round first. Use `adb devices -l` to identify the Samsung and set `$env:SAMSUNG_SERIAL` to its serial locally. The [published records](../../trace/README.md#public-verification-records) use aliases. These commands stop the app and start a fresh debug session. Tap PLAY → CLASSIC.

```powershell
adb -s $env:SAMSUNG_SERIAL shell am force-stop com.acp.snakemath
adb -s $env:SAMSUNG_SERIAL shell am start -W -n com.acp.snakemath/.app.MainActivity --es smRendererMode visible_shading --es smRunId samsungManual
```

To return to reference, run the first command again and open the app from its icon. Normal phone display settings apply during manual play. Traces used a temporary 60 Hz cap.

Recheck the Samsung results offline with `python "$dir/compare.py" "$dir/samsung-attempts.json"` and `python "$dir/wrap_report.py"`. The latter needs the local parse-clean CSVs. Both initial play attempts had zero eligible exposure before the registered restarts. The [comparison receipt](receipts/samsung-comparison.json) links the full arm metrics by relative path and includes the matched and eligible turns.

## Physical device

The [Samsung ledger](receipts/samsung-ledger.json) carries forward the original Vivo time under [DD-030](../../decisions/DD-030-samsung-device-test.md). The remaining allowance cannot support another series. The writer blocks reuse of the earlier Vivo balance. The procedure below describes the original protocol.

Run only after passing API 34 qualification, within the same approved 2,700-second allowance. The single writer locks the ledger, checks identity, 60 Hz, battery, thermal context, both original APKs and backups, then installs and verifies the qualified pair. It uses replacement installs only. It repeats the seam and count assertions and checks the full board evidence before starting any trace. The writer registers all six IDs together. Budget calculations include setup, transfers, waits and retries. The initial pre-play cutoff is 1,800 seconds. A slow install increases the restoration reserve and brings both cutoffs forward.

```powershell
python "$dir/vivo.py" --serial $vivo --register "$dir/attempts.json"
```

After the four replays the writer waits for Dev. Only after confirmation, the operator writes `ready` into `local/<VivoRun>-reference` and then `local/<VivoRun>-corrected` at the respective prompts. A different response skips the launch. Both play windows use ordinary Home → PLAY → CLASSIC and real swipes only. Aim for 32 cells, and record hesitations or late turns separately for each renderer. The writer restores the actual starting APKs and checks both installed hashes on exit. An interrupted writer with a saved original pair prioritizes recovery on restart. Keep the ledger intact.

## Offline processing

After restoration, analyze each captured run, retaining failed attempts and raw chunks under `local/`. Compare the registered series only.

```powershell
python "$dir/analyze.py" "$dir/local/$runId"
python "$dir/compare.py" "$dir/attempts.json"
git diff --check
```

Use `metrics-parse-clean.json` for comparisons. The broader `metrics.json` retains observations outside the parse-clean set. Trace gaps stay within chunk, process, session and pause boundaries. The first 25 eligible seconds of straight four-copy DOWN include the whole final gap. See [ISS-022](../../issues/ISS-022-vivo-trace-slice-depth.md) for tracing limits. Pair equal chronological counts by length band and queue depth, retaining every eligible sample separately. The response clock starts at swipe recognition. It excludes physical touch travel before recognition.
