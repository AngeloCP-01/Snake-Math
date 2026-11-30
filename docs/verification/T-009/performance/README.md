# T-009 production-interval playback evidence

These are **debug x86_64 emulator measurements**, not release/physical-device smoothness acceptance. Classic uses the production `GameViewModel`, `ClassicGameRoute`, renderer and real Android monotonic/frame clocks at **240ms per logical interval**. Test-only deterministic Hamiltonian steering avoids accidental self-collision. Short starts at six cells; long starts at half the board (96 phone / 160 tablet). Apples/growth and actual committed counts are recorded per run. These synthetic initial lengths are not ordinary production starts.

`measure_frames.py` waits for a matching per-run readiness marker written after playback starts, warms for three seconds, resets `dumpsys gfxinfo`, samples for approximately 30 seconds and saves raw `framestats`. The native fixture holds playback for 60 seconds and asserts underlying RUNNING, more than 30 commits and explicit Pause at the end. `collect_measurements.py` runs one device/playback at a time, force-stops only the app between cases and copies the actual paused fixture image separately. Emulators stay visible in Studio; none is launched/restarted by these scripts.

Every successful sample has `<profile>-<length>.json` metadata, `.txt` raw counters, `-instrumentation.log`, `-display.txt` and `-paused-fixture.png`. **The plain `.png` is an after-instrumentation screen capture**; it may show the launcher and is not gameplay evidence. This reviewer-noted minor helper issue remains deferred. The separate `-paused-fixture.png` comes from the native fixture’s `files/t009/measurement.png`, captured after the owner’s Pause command. That bitmap can precede the overlay’s next composition/draw: the inspected phone-long image shows the last gameplay presentation, not a visible Pause card. Native appearance/overlay acceptance uses the separate screen fixtures linked from the main verification index.

The raw `gfxinfo` histogram and jank counters cover the reset window. The [T-008 analyzer](../../T-008/summarize_frames.py) produces `.analysis.json` from the bounded recent frame buffer: app draw is `DrawStart→SyncQueued`, render issue is `IssueDrawCommandsStart→SwapBuffers`, end-to-end is `IntendedVsync→FrameCompleted`; only Flags=0 records with positive end-to-end duration below five seconds are included. The buffer percentiles must not be described as all frames in the window. T-008’s slow 960ms inspection playback and 385-visit repeated route are different workloads.

## Failed and incomplete attempts

- [Initial helper failure](../measure-phone-short.log): no matching actual-playback readiness; no valid controlled measurement claim.
- [Direct diagnostic fixture](../measurement-diagnostic.log): native test succeeds, 183 commits over approximately 68 seconds. No controlled warm-up/reset window; retained as harness/playback diagnosis, not a replacement baseline.
- [Phone focus timeout](../measure-phone-short-current.log): instrumentation ends with `keyDispatchingTimedOut`, waiting 5034ms for focus loss. [ISS-015](../../../issues/ISS-015-classic-tablet-focus-anr.md) preserves Android diagnostics; cause unknown.
- [Pre-fix short/long outcomes](pre-harness-fix/isolated-outcomes.json) retain controlled raw windows but the host helper timed out waiting for native completion. They are **incomplete attempts**, not successful measured fixtures. The first short window reports 398/405 janky frames; this was the preliminary result shown to Dev before requesting the follow-up proposal.
- The test fixture paused via `ActivityScenario.onActivity`, whose locally installed AndroidX Test 1.7.0 source calls `waitForIdleSync` first. Continuous drawing on these slow hosts can delay that action. The fixture now pauses through `Instrumentation.runOnMainSync`; only test code changed. The host’s post-window completion allowance is now 120 seconds instead of 40, without extending the 30-second counter window. [Final harness build](../final-harness-build.log) passes. This evidence-collection correction does not diagnose or resolve the renderer cost or focus ANRs.
- A subsequent fixture attempt failed its initial foreground assertion: idle did not establish that the Compose route lifecycle effect had attached. [Startup trace](../diagnostics/final-fixture-startup-tests.log) and [before-readiness-fix attempts](before-ready-fix/) are retained. The test now starts through its real foreground-eligible state collector and signals a bounded latch only after RUNNING; it does not bypass eligibility. [Final readiness build](../final-harness-ready-build.log) passes assembly/JVM task/lint. Production source is unchanged by either fixture correction.
- With readiness corrected, the final phone-short window is collected, then the native fixture fails on a null Android screenshot at its final `Bitmap.compress` call. Its raw window is usable with that limitation; its [instrumentation receipt](phone-short-instrumentation.log) is a failure, and it has no successful-fixture metadata/image claim. [ISS-014](../../../issues/ISS-014-renderer-black-capture-after-interruption.md) records this distinct capture symptom without asserting a shared cause.

The original pre-fix helper logs remain beside the verification index. New runs are justified by the reproduced completion timeout and identified idle wait, rather than used to hide either failure.

## Final windows and outcomes (2026-11-30)

[Final outcomes](isolated-outcomes.json), [normalized frame summary](summary.json) and per-sample raw/native receipts are retained. The collection command exits **1**, because phone-short fails at capture; the other three cases each report `OK (1 test)`. No opt-in failure is converted into a passing regression.

| Sample / host | Initial → final cells | Host window / device counter span (s) | Full fixture outcome |
|---|---|---|---|
| [Phone short](phone-short.txt), API34 Pixel 6 Pro AVD | 6 → unknown final metadata | Unknown / 30.48 | [Failed final screenshot](phone-short-instrumentation.log); raw playback window retained, final metadata/image unavailable |
| [Phone long](phone-long.txt), API34 | 96 → 98 | 31.86 / 30.59 | [Pass](phone-long-instrumentation.log); [metadata](phone-long.json): 61 commits / 60.97s playback |
| [Tablet short](tablet-short.txt), API36 Pixel Tablet | 6 → 6 | 31.02 / 38.72 | [Pass](tablet-short-instrumentation.log); [metadata](tablet-short.json): 195 commits / 60.36s playback |
| [Tablet long](tablet-long.txt), API36 | 160 → 160 | 31.48 / 30.76 | [Pass](tablet-long-instrumentation.log); [metadata](tablet-long.json): 94 commits / 60.86s playback |

Host duration starts after the reset command returns and ends after the dump returns; device span is approximately `Uptime - Stats since` from the raw report. These are different boundaries/clocks, and reset/dump command latency is included differently. The tablet-short discrepancy is retained rather than forcing both values to 30 seconds; its cause is not established. No normalized frame-rate comparison is inferred from these spans.

| Sample | Full-window jank | Full histogram p50 / p95 (ms) | Recent app-draw p50 / p95 (ms) | Recent end-to-end p50 / p95 (ms) | Recent samples |
|---|---|---|---|---|---|
| Phone short | 346/356 (97.19%) | 150 / 350 | 23.80 / 60.77 | 160.70 / 366.85 | 117 |
| Phone long | 71/71 (100%) | 1050 / 1800 | 183.15 / 500.17 | 1247.67 / 1985.31 | 70 |
| Tablet short | 654/747 (87.55%) | 105 / 200 | 13.03 / 36.52 | 93.58 / 188.58 | 116 |
| Tablet long | 113/113 (100%) | 600 / 1300 | 106.22 / 266.20 | 727.32 / 1434.45 | 112 |

All runs use font scale 1.0. Both AVDs remain running in Android Studio; app playback is stopped after each case. The sampled frame cost is far above the available display budget, especially at long lengths. Logical no-catch-up behavior means blocked delivery does not produce compensating move bursts; the actual commit counts above do not establish that moves arrive every 240ms under this load. One window per case and these debug hosts cannot establish stable comparative speedups, causality or player-device smoothness. No optimization or appearance change was made in response to the numbers.

The three separate post-Pause-command fixture captures are [phone long](phone-long-paused-fixture.png), [tablet short](tablet-short-paused-fixture.png) and [tablet long](tablet-long-paused-fixture.png); use the capture-timing limitation above. There is no successful phone-short final screenshot claim.

## Acceptance disposition

Frame cost and focus-timeout acceptance remain open in [ISS-013](../../../issues/ISS-013-renderer-dense-frame-cost.md) and [ISS-015](../../../issues/ISS-015-classic-tablet-focus-anr.md). Dev requested [P-010](../../../requirements/P-010-classic-performance-and-anr-diagnosis.md) on 2026-11-30; it proposes bounded causal diagnosis before a focused fix. No visual simplification, length cap, clock change or renderer redesign is introduced to improve these numbers.

These measurements do not identify CPU/GPU/allocation causes, establish API23 or physical/release performance, or close inherited M1/M3 coverage. Inspect actual per-run metadata and instrumentation success before treating a raw file as a completed sample.
