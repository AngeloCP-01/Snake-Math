# T-010 — bounded Classic diagnosis

Session B, 2026-11-30. Approved [T-010](../../requirements/T-010-classic-performance-and-anr-diagnosis.md),
agreed [P-010](../../requirements/P-010-classic-performance-and-anr-diagnosis.md),
[DD-020](../../decisions/DD-020-bounded-classic-diagnosis.md). Requested `sol-high`,
inline; exact main runtime model ID/profile is not exposed. Local Superpowers
7.0.1 was read from the installed Windows package.

**Finding:** Debug-emulator playback is dominated by render/presentation work,
with additional main-thread recording cost at longer lengths. This narrows the
performance boundary; it does not demonstrate a safe single-symbol correction,
identify the old ANR/device-stall causes, or establish physical/release smoothness.
No production code, historical fixture/helper, toolchain, artwork or gameplay changed.
The bounded investigation is complete, with a render-boundary finding and
inconclusive ANR/stall attribution. [Worklog](../../worklog/T-010-2026-11-30.md).

**Subsequent review corrections:** Dev authorized fixing all five findings in the
[follow-up review](review-follow-up.md). [Corrections and RED→GREEN evidence](review-fixes/README.md)
cover atomic ledger writes, profile readiness, counter reconciliation, numeric
trace loss/coverage and Home destination confirmation. **38 offline tests pass**;
[latest offline interpretation](review-fixes/validation.json) verifies **1,338
original artifacts unchanged**, all eight attempts and six traces. Both retained
Home arrivals are **unknown**; valid PNG bytes are independent of destination state.

## Provenance and host

- Checkout `da46b2b17e457b8176c36effea35a84ade659570` on `main`; app/build content
  matches functional source `0a76380c163e7728d072afd37f9198e6a9443928` exactly.
  [Runtime diff](setup/published-runtime-diff/stdout) is empty. Each attempt retains
  HEAD/status/dirty patch, APK hashes, installed package/version, settings and commands.
  Existing uncommitted P-010/T-010/DD-020/tracker planning records were preserved.
- API34 x86_64 phone, `emulator-5554`, 1440×3120, 560dpi, sw411dp portrait;
  display receipt reports 60Hz. Dev explicitly confirmed visibility in Studio's
  Running Devices in this conversation. [Initial health](initial-host.json),
  [configuration/install/hash receipt](setup.json), [display](setup/display/stdout),
  [host process counters](initial-host-processes.json). Before/after guest load,
  focus, PIDs and health are retained per attempt. Cumulative host process CPU
  counters are not a sampled host scheduling/pressure profile.
- Existing Python **3.12.7** executable:
  `C:/Users/ThinkPad/.pyenv/pyenv-win/versions/3.12.7/python.exe`.
  Existing ADB: `C:/Users/ThinkPad/AppData/Local/Android/Sdk/platform-tools/adb.exe`.
  Existing on-device Perfetto v34; existing Studio `traceconv.exe` performs offline
  conversion. No SDK, Python package or tracing dependency was installed.
- Installed app SHA-256 `a7c8f1f7b51fe8b3b023c422784f360b1dbbdd45144cf9e3370398477419489a`;
  installed test APK `757b62817f6747b3a307d2928264d387eea6001b26f10f6583186e5984acd3ea`.
  Each was installed once with a 120s deadline and checked against on-device
  `sha256sum` of the installed `base.apk`. Version 0.1.0 / code 1, debug build.
- API36 tablet unavailable; only the phone was connected. No emulator or ADB
  server was launched/restarted. Physical/release/API23 coverage remains absent.

## Matrix and preserved failures

[Attempt ledger](attempts.json), [effort ledger](effort.json), [findings](findings.md).
[Execution ledger/ruling](execution-ledger.md) preserves the inline handoff after
removal of this task's temporary execution files. Conservatively charged active
implementation-session investigation/review work is **29.15 minutes**, under 120; build execution is
7.916s and final native execution 351.902s in separate intervals. Record-only work
is excluded, and that session's overlapping final review/correction work is charged
to the cap. Subsequent review/correction effort is not measured in that historical
ledger; 29.15 minutes is not a whole-unit total. No additional device attempt occurred.
All eight actual attempts were sequential, with two attempts per phone case;
failed preparation counts. The third slots were left unused after the no-fix
decision. Four tablet cases are explicitly unexecuted, not failures or passes.

| Approved case | Attempt 1 | Targeted attempt 2 |
|---|---|---|
| `phone_short` | [Stopped before playback](phone_short/01-before-a52b5bf36dd0/receipt.json): new collector expected an absent unconditional dump header | [Valid fixture/window](phone_short/02-diagnostic-4df7f0807c06/receipt.json); streamed trace has no recorded loss |
| `phone_long` | [Partial](phone_long/01-before-ea1b687a9ea7/receipt.json): native fixture passed, fresh movement/image retained; collector lacked focus field, no controlled frame window | [Valid fixture/window](phone_long/02-diagnostic-b5433f1b0c85/receipt.json); streamed trace has no recorded loss |
| `phone_journey` | [Home tap issued; arrival unknown](phone_journey/01-before-7a938dc64a53/receipt.json); Home capture shows Pause, initial ring trace loses early events | [Home tap issued; arrival unknown](phone_journey/02-diagnostic-be48ed27a099/receipt.json); Home capture shows Pause, streamed transition trace has no recorded loss |
| `phone_focus` | [One lifecycle test passes](phone_focus/01-before-9ab44112c2f6/receipt.json); initial ring trace loses entry/exit | [One lifecycle test passes](phone_focus/02-diagnostic-638509cbc678/receipt.json); streamed entry/background/resume/exit trace, no recorded loss |
| `tablet_short`, `tablet_long`, `tablet_journey`, `tablet_focus` | Unavailable | Unexecuted |

Receipt classification deliberately keeps instrumentation, movement, counters,
screenshots, readiness and trace health independent. An ordinary journey is not
an instrumentation run or deterministic movement fixture; those fields remain
unknown. Original receipts retain `captured_loss_unknown`; subsequent
`trace-analysis.json` records actual loss statistics without rewriting receipts.
[Supplemental statuses](supplemental-status.json) apply the reviewed PNG freshness/
completeness, counter/PID and trace-loss checks offline to those retained artifacts.
Those historical interpretations are preserved. [Review-fix validation](review-fixes/validation.json)
adds stricter numeric/channel coverage checks and an independent Home-arrival field;
it is the latest interpretation, without rewriting original receipts or analyses.
Both controlled attempt-2 samples pass the stricter checks; all four transition
attempts have valid captured PNGs, independent of missing fixture-only metadata.
The overall bounded investigation outcome is distinct from a receipt's partial
classification. A post-instrumentation launcher image is never gameplay evidence.

## Frame and trace findings

Both playback windows use the unchanged production owner/renderer, 240ms,
`Random(9)`, valid cycle steering, matching run-ID readiness, ≥3s warm-up,
gfx reset and ≥30s observation. Short/long are different workloads, not a before/
after optimization. Synthetic starting lengths are 6 and 96; ordinary play still
starts at six. Growth during the fixtures is retained.

| Phone window | Initial → final length | Commits / fixture elapsed | Full-window jank | Full-window p50 / p95 |
|---|---|---|---|---|
| Short attempt 2 | 6 → 9 | 211 / 60.068s | 604/709 (85.19%) | 93 / 150ms |
| Long attempt 2 | 96 → 99 | 148 / 60.131s | 184/184 (100%) | 400 / 550ms |

Raw counter windows span 30.328s and 30.531s on the host. [Summary](summary.json)
also separates the bounded **119-frame recent buffers**: short/long app-draw p50
6.13/20.84ms, render-issue p50 42.37/155.74ms and end-to-end p50
134.74/506.04ms. These are not full-window percentiles or universal FPS results.

The streamed scheduler/atrace traces identify RenderThread as the largest individual app CPU thread
and show the main thread waiting in `postAndWait`; see [findings](findings.md).
Nested slices are inclusive, overlap, and cannot be added. All traces report 35
unsupported vendor graphics ftrace events; scheduler and generic gfx/view/wm/am/
input/binder data remain available. GPU, allocation, exact Kotlin-method and host
scheduling causes remain unknown. No-renderer-defect or no-owner-defect conclusion
is inferred from the absence of a method-level profile.

Both ordinary journeys issued the planned inputs through the Home tap, with
healthy postchecks; their Home destination remains unverified because both Home
captures still show PAUSED and no destination-specific confirmation was collected.
Both focused lifecycle tests pass. [Last ANR](phone_focus/02-diagnostic-638509cbc678/043-last-anr/stdout)
reports none since boot. That is non-reproduction; ISS-013/015/016 stay open.

## Checks

- Collector failure-path tests: [initial missing-module RED](collector-red.log),
  [unimplemented-contract RED](collector-contract-red.log),
  [profile/writer assertion RED](collector-validation-red.log),
  [analysis RED](collector-analysis-red.log), [13-test GREEN](collector-analysis-green.log).
  [Original Session B final GREEN](collector-final-clock-green.log): **22 tests pass** after the
  [review regression RED](collector-review-red.log). Initial RED errors are feature/stub
  errors, not represented as assertion failures. Final trace-status coverage also
  exposed a clock-resolution-sensitive deadline test; its Windows monotonic clock
  is now deterministic. Failed intermediate runs are retained and explained in review.md.
- Subsequent user-authorized review corrections: **38 tests pass**, with separate
  [ledger/readiness/counter/trace/Home RED→GREEN receipts](review-fixes/README.md).
  Offline replay verifies both current playback windows still pass strict checks,
  all six trace thread metrics are unchanged and both Home arrivals remain unknown.
- Exact baseline `assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug`
  passes: [log](baseline-build-cache.log), [exit/timing](baseline-build-cache.json),
  [counts](baseline-counts.json), [XML/lint](baseline-reports/). **92 existing JVM
  results, 0 failures/errors; lint 0 errors / 29 warnings**. Unchanged tasks were
  UP-TO-DATE; no fresh forced JVM execution is claimed. The first sandbox cache
  access failure is preserved in [baseline-build.log](baseline-build.log).
- One final API34 product regression, without `measure=true`, **passes 87 product
  tests plus 2 expected opt-in assumptions**, no product failures/errors;
  Gradle exit 0 in 351.891s under the 20-minute deadline: [log](final-phone-product.log),
  [counts/exception classification](native-counts.json), [raw XML](native-reports/).
  XML serializes the two `org.junit.AssumptionViolatedException` cases as failure
  elements; they are classified by exception type/text rather than silently omitted.
  No conditional app fix was selected, so no extra build or post-fix case is needed.
- Active investigation stopped at matrix completion on 2026-11-30, before the
  120-minute cap. Build/native execution wall time is separate; final records
  and review do not authorize more profiling. See [effort.json](effort.json).
- [Implementation-session review/dispositions](review.md) complete; its five important
  collector findings have RED→GREEN regressions, and wording of one CPU claim was
  corrected. No app/historical harness fix or extra profiling attempt followed.
  The [subsequent two-axis review](review-follow-up.md) found five further issues;
  Dev authorized their [offline corrections](review-fixes/README.md), now resolved.
  Publication was not assumed during implementation/review. Dev subsequently
  explicitly authorized commit/push; [publication receipts](publication/README.md)
  record fresh checks and actual remote status.

## Reproduction and bounds

Future device collection requires its own open approved allowance; the current
matrix is closed. The CLI requires explicit ADB/serial/case/phase/output and derives
attempt number from `attempts.json`. Do not delete/reset that ledger to retry.

```powershell
$PythonPath = 'C:/Users/ThinkPad/.pyenv/pyenv-win/versions/3.12.7/python.exe'
& $PythonPath -m unittest discover -s docs/verification/T-010 -p 'test_collect.py'
# Collector invocation shape (not a request to reopen the closed matrix):
# & $PythonPath docs/verification/T-010/collect.py --adb <existing-adb> --serial <host> --case phone_short --phase diagnostic --output <evidence-directory>
```

`run_bounded` uses argument vectors, direct stdout/stderr files and terminates
only its own timed-out client. Limits: health/metadata 10s, dumps/pulls 30s,
install 120s, actual readiness 30s, instrumentation from launch 120s, attempt
300s; unit invocation 60s, Gradle build 15min, native suite 20min. No automatic
case retries. Start/final metadata and screenshot archives precede removal of
only the three generated `files/t009/measurement*` files; preferences are untouched.
The final fixture lacks a run ID, so absence + one writer + matching fresh start
is mandatory. A screenshot/test failure does not erase independent metrics.

Offline trace conversion uses the bundled
`C:/Program Files/Android/Android Studio/plugins/android/resources/traceconv/traceconv.exe`
with `json <trace.pftrace> <trace.json>` and a 30s deadline. Import
`collect.analyze_trace(json.loads(...))` to reproduce `trace-analysis.json`.
Recent frame analysis uses unchanged `../T-008/summarize_frames.py <raw-stdout>`.
Large originals remain locally and are ignored by this evidence directory's
`.gitignore`; **lossless gzip copies** are included, with original/archive and
decompressed SHA-256 values in [archives.json](archives.json). Restore a binary
trace from its adjacent `.pftrace.gz` with Python `gzip.open` / `shutil.copyfileobj`
and verify the original hash before conversion. No failed receipt was overwritten
or relabelled during packaging.
