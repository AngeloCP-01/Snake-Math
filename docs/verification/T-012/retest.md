# T-012 diagnostic APK and Vivo capture handoff

Use the [debug APK](local/apk/snake-math-t012-debug.apk) for ordinary Classic play. Install the [companion APK](local/apk/snake-math-t012-debug-test.apk) for the controlled cases. Verify the hashes against the paired [APK identities](receipts/apk-identities.json). Keep the phone unlocked and use `adb install -r` for app upgrades with data retention.

The Vivo reports model `V2430`, Android 15, API 35. The installed runner is `com.acp.snakemath.test/androidx.test.runner.AndroidJUnitRunner`. The ordinary regression suite skips the opt-in fixture when the case arguments are absent.

## Studio System Activities

1. Keep the same display conditions and trace settings for all cases. Choose a fresh run ID using letters, digits, hyphens or underscores, up to 32 characters.
2. Start this command in a terminal. Set `$serial`, `$case` and `$run` for this capture.

   ```powershell
   adb -s $serial shell am instrument -w -r -e class 'com.acp.snakemath.feature.classic.ClassicEdgeTraceTest#productionEdgeTraceFixture' -e smEdgeCase $case -e smRunId $run com.acp.snakemath.test/androidx.test.runner.AndroidJUnitRunner
   ```

3. In a second terminal, wait for the readiness receipt. It gives the PID of the instrumentation-launched game process. Use that process in Studio Profiler and start **Capture System Activities** with app tracing, graphics/view slices and FrameTimeline.

   ```powershell
   adb -s $serial shell run-as com.acp.snakemath cat "files/t012/$run.ready.json"
   ```

4. Release the gate within 45 seconds of readiness, after recording starts. The fixture waits three seconds and starts its four replays.

   ```powershell
   adb -s $serial shell run-as com.acp.snakemath touch "files/t012/$run.start"
   ```

5. Stop recording after the final target appears and the fixture closes. Aim for a 10–20 second capture. Save the run-specific receipt and export the trace.

   ```powershell
   adb -s $serial shell run-as com.acp.snakemath cat "files/t012/$run.result.json"
   ```

## ADB Perfetto capture

When Studio Profiler controls are unavailable, the helper runs the same gated fixture and uses Android's Perfetto service. It records for 17 seconds, waits for data sources before releasing the gate, and writes logs, attempt outcome, and any retained receipts under `local/<run-id>/`. Use one capture at a time. [Perfetto CLI](https://perfetto.dev/docs/reference/perfetto-cli)

```powershell
python docs/verification/T-012/capture.py $serial $case $run
trace_processor_shell query --full-sort --format csv -f docs/verification/T-012/compare.sql "docs/verification/T-012/local/$run/capture.pftrace"
```

| Case | Target after UP, UP | Target translations |
| --- | --- | --- |
| `interior_straight` | UP to (6,2) | 1 |
| `interior_turn` | RIGHT to (7,3) | 1 |
| `straight_wrap` | UP to (6,14) | 2 |
| `turn_at_wrap` | RIGHT to (7,15) | 2 |

Record at most two started attempts per named Vivo case and one optional ordinary-play capture within 90 active minutes. The helper uses 10-second ordinary ADB, 30-second pull, 120-second fixture, and 180-second attempt deadlines. The preceding logical crossing in the two edge cases has its own marker.

Qualify from the receipt and the trace together. Require paired move markers, the expected lead-ins and target, the expected copy count, and matched target and following displayed poses. Keep gaps with entry or exit endpoints separate from gaps within the target. A missing endpoint leaves that boundary unmeasured. Check the health output for losses that affect the measured windows before including a replay. Compare the same number of complete targets per case, with at least three, and report actual plan-to-commit exposure.

The approved interior paths both submitted two translations in the captured Vivo runs. Padded route bounds explain the extra copy even with no logical crossing. The table keeps the original single-copy acceptance criteria. [ISS-020](../../issues/ISS-020-vivo-interior-fixture-copy-count.md)
