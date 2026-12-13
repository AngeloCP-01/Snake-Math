# T-015 experiment and baseline

Session B preflight ran on `gpt-6.3-astra` high. Dev switched the same conversation to `gpt-6.2-sol` high and resumed inline after the baseline recheck. Both profiles are confirmed in the live turn metadata. The findings link to build, parity, input and device evidence as it is produced. [Approved task](../../requirements/T-015-vivo-visible-shading.md), [findings](findings.md), [registered Vivo attempts](attempts.json)

## Verified before implementation

The [baseline receipt](receipts/baseline.json) records the branch, full HEAD, SHA-256 values and source differences. Keep this checkout on `feature/t011-renderer-performance` at `ac44a7dd088e1546ea3b9fb935df0ed3cc75be51`. The ignored `local/baseline/` folder contains a verified byte snapshot in `checkout.zip`, its `checkout.sha256` manifest, Git status, index listing, tracked patch and raw trace manifest. It covers 2,647 tracked files including 18 modified files, plus 1,558 non-ignored untracked files. Nothing was staged. Git warned about inaccessible global ignore settings and possible future CRLF conversion of GameBoard.kt. The snapshot uses working file bytes.

- All 15 [preserved artifacts](../T-014/receipts/preservation-recheck.json) matched, including all three manual traces. The separate T-013 debug archive also matched. The earlier pending manifest has the same four documented differences among 1,309 entries.
- The [measured](../T-014/receipts/two-axis-apk-identities.json) and [launch guard](../T-014/receipts/stale-launch-apk-identities.json) APKs and their input manifests matched their receipts. Current files match all 135 guard inputs. Only ClassicRendererExperiment.kt and ClassicRendererExperimentTest.kt differ from the measured manifest, consistent with the [launch fix](../T-014/review.md). Keep the measured pair together for the clip diagnostic. Build the new pair from the guarded checkout.
- All 144 raw chunks from the five [comparison runs](../T-014/receipts/32-cell-shading-comparison.json) matched their attempt sizes and hashes. The [archived swap](../T-014/receipts/t014-vivo-32-flat-02/metrics-parse-clean.json) maps app frame 52203767 to display 52203921 in `t014-vivo-32-flat-02/chunk-19/capture.pftrace`. The T-014 Trace Processor hash matches its [recorded identity](../T-014/README.md). The independent offline analysis is still due in Step 6.

## Capture and analysis

Use Python 3.11 or newer. Select the pair and role before each capture. The capture writes a manifest and verifies installed APK hashes before launching. The app fixture uses `files/t014/<runId>` on both pairs. The local writer lock applies per device. Use a fresh ASCII run ID of up to 32 letters, digits, underscores or hyphens. [Measured APKs](../T-014/receipts/two-axis-apk-identities.json), [T-015 APKs](receipts/apk-identities.json)

The capture arguments are serial, run ID, mode, scenario and seconds. API 34 qualification defaults to role `qualification`. For Vivo use the registered role and supply the UTC wall-clock deadline from the setup ledger. Use seven-second chunks for the controlled replay. [Approved attempt order](../../requirements/T-015-vivo-visible-shading.md#steps)

```powershell
python docs/verification/T-015/capture.py $serial $runId $mode replay 215 --chunk-seconds 7 --replay-route two_axis_wrap --pair $pair --role $role --budget-end $deadline
python docs/verification/T-015/analyze.py "docs/verification/T-015/local/$runId"
python docs/verification/T-015/compare.py docs/verification/T-015/attempts.json
```

For ordinary play use `ordinary` and omit the replay route. Enter Classic through Home and use the board’s swipe controls. The analysis produces broad and parse-clean timing summaries, an ordinary 19+ cell view, and per-chunk frame, event and health exports. The Windows Trace Processor defaults to the preserved T-014 executable. Set `SM_TRACE_PROCESSOR` only when supplying a replacement with a recorded identity.

## Execution record

Superpowers 7.1.0 was readable at `C:/Users/ThinkPad/.codex/plugins/cache/openai-curated-remote/superpowers/7.1.0/skills/`. Its `task-start` helper expects a Task 1 heading. Session B used the approved numbered steps directly and kept the ledger under `.superpowers/sdd/T-015-vivo-visible-shading/`. The baseline snapshot and archived artifacts stay available for the final preservation recheck.
