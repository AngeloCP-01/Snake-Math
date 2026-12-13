# T-014 Classic renderer investigation

[Task and acceptance gates](../../requirements/T-014-vivo-renderer-upload-investigation.md) · [Attempt register](attempts.json) · [Findings](findings.md) · [Astra High follow-up](handoff.md)

## APKs and prerequisites

Use the debug and companion paths and SHA-256 values in [APK identities](receipts/apk-identities.json). Install the pair with `adb -s <serial> install -r <apk>` and verify both installed base APK hashes. The [source manifest](receipts/build-inputs.sha256) identifies the source used for the APKs. The release inspection reads these same archived artifacts.

Use Python 3.11 or newer, ADB and Perfetto Trace Processor. If the processor is outside PATH, set `SM_TRACE_PROCESSOR` to its executable path. The Windows v59.1 processor used here has SHA-256 `3acc5aca1c764541033a82ba3bb0a47524b5c3c0aa194eea8d9a7b0cdb346bdc`. [Trace Processor installation](https://perfetto.dev/docs/analysis/trace-processor)

## Capture and analysis

```powershell
python docs/verification/T-014/capture.py <serial> <fresh-run-id> reference replay 17
python docs/verification/T-014/analyze.py docs/verification/T-014/local/<fresh-run-id>
```

The replay claims its run ID on-device and confirms foreground readiness. Perfetto acknowledges data-source startup before the collector opens the movement gate. The fixture checks the ordered 11-cell start, zero score and growth, DOWN commits and wraps, and the configured 240 ms interval. The trace supplies the copy count and display timing. Use `ordinary` to collect a cold launch, enter Classic through Home, and play using swipes. Collect coordinated ordinary play in the 10–12-cell band when Dev is available.

Use the [separate two-axis APK identities](receipts/two-axis-apk-identities.json) and add `--replay-route two_axis_wrap` to exercise 32 cells. The fixture verifies a 42-move lap, turns on and just after crossings, and wraps on both axes. The original 11-cell route remains the default. [Course decision](../../decisions/DD-026-two-axis-dense-vivo-replay.md)

The collector keeps one trace writer per device and preserves each chunk and its boundary independently. The default qualifies a 60-second window. On the Vivo, use `--chunk-seconds 7` for the controlled runs after the longer recording reached the slice nesting limit. Trace fragments, APKs, full CSVs, and the checkout snapshot live in ignored `local/`. Each started run writes `attempt.json`. Replay attempts also preserve the fixture result when available. An interrupted or missing receipt remains an explicit failure. The capture command prints elapsed time and the chunk hashes. [Device trace limitation](../../issues/ISS-022-vivo-trace-slice-depth.md)

Each chunk is checked against its SHA-256 before analysis. The query audits original and resynced UI frame tokens against app tokens and SurfaceFlinger presentations. RenderThread attribution uses the matching `DrawFrames` token. The analysis keeps candidates and their dispositions in `eligibility.csv` and reports qualifying exposure and timings in `metrics.json`. For ordinary play, `ordinary-all-lengths.json` also covers the observable play outside the 10–12-cell band. The separate health query and query logs stay alongside each chunk. A gap is an upload signature when it exceeds 500 ms and an upload on the associated RenderThread frame overlaps more than half of it.

`metrics-parse-clean.json` excludes chunks with reported systrace parse errors. SurfaceFrame and display associations in the broader metrics remain available for inspection. The analyzer keeps absent crossing facts in an unknown stratum and uses the greatest gap overlap among uploads on the associated frame. The static-board comparison uses trace-wide static markers, including the retained sibling layer.

## Preservation

The [preflight receipt](receipts/preflight.json) identifies the branch and HEAD, the preserved checkout snapshot, the three Vivo trace hashes and the T-011 through T-013 artifacts verified against the prior receipts. [Expected hashes](receipts/preserved-artifacts.sha256)
