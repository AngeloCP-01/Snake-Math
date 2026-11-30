# T-009 production-interval playback evidence

Archived implementation-session narrative. Relative links were corrected for this archive directory during publication review on 2026-11-30; raw samples and instrumentation receipts are unchanged. See the [current performance index](../README.md) for the final outcomes. The preceding verification commit retains the original copied README.

These are **debug x86_64 emulator measurements**, not release/physical-device smoothness acceptance. Classic uses the production `GameViewModel`, `ClassicGameRoute`, renderer and real Android monotonic/frame clocks at **240ms per logical interval**. Test-only deterministic Hamiltonian steering avoids accidental self-collision. Short starts at six cells; long starts at half the board (96 phone / 160 tablet). Apples/growth and actual committed counts are recorded per run. These synthetic initial lengths are not ordinary production starts.

`measure_frames.py` waits for a matching per-run readiness marker written after playback starts, warms for three seconds, resets `dumpsys gfxinfo`, samples for approximately 30 seconds and saves raw `framestats`. The native fixture holds playback for 60 seconds and asserts underlying RUNNING, more than 30 commits and explicit Pause at the end. `collect_measurements.py` runs one device/playback at a time, force-stops only the app between cases and copies the actual paused fixture image separately. Emulators stay visible in Studio; none is launched/restarted by these scripts.

Every successful sample has `<profile>-<length>.json` metadata, `.txt` raw counters, `-instrumentation.log`, `-display.txt` and `-paused-fixture.png`. **The plain `.png` is an after-instrumentation screen capture**; it may show the launcher and is not gameplay evidence. This reviewer-noted minor helper issue remains deferred. The separate `-paused-fixture.png` comes from the native fixture’s `files/t009/measurement.png`.

The raw `gfxinfo` histogram and jank counters cover the reset window. The [T-008 analyzer](../../../T-008/summarize_frames.py) produces `.analysis.json` from the bounded recent frame buffer: app draw is `DrawStart→SyncQueued`, render issue is `IssueDrawCommandsStart→SwapBuffers`, end-to-end is `IntendedVsync→FrameCompleted`; only Flags=0 records with positive end-to-end duration below five seconds are included. The buffer percentiles must not be described as all frames in the window. T-008’s slow 960ms inspection playback and 385-visit repeated route are different workloads.

## Failed and incomplete attempts

- [Initial helper failure](../../measure-phone-short.log): no matching actual-playback readiness; no valid controlled measurement claim.
- [Direct diagnostic fixture](../../measurement-diagnostic.log): native test succeeds, 183 commits over approximately 68 seconds. No controlled warm-up/reset window; retained as harness/playback diagnosis, not a replacement baseline.
- [Phone focus timeout](../../measure-phone-short-current.log): instrumentation ends with `keyDispatchingTimedOut`, waiting 5034ms for focus loss. [ISS-015](../../../../issues/ISS-015-classic-tablet-focus-anr.md) preserves Android diagnostics; cause unknown.
- [Pre-fix short/long outcomes](../pre-harness-fix/isolated-outcomes.json) retain controlled raw windows but the host helper timed out waiting for native completion. They are **incomplete attempts**, not successful measured fixtures. The first short window reports 398/405 janky frames; this was the preliminary result shown to Dev before requesting the follow-up proposal.
- The test fixture paused via `ActivityScenario.onActivity`, whose locally installed AndroidX Test 1.7.0 source calls `waitForIdleSync` first. Continuous drawing on these slow hosts can delay that action. The fixture now pauses through `Instrumentation.runOnMainSync`; only test code changed. The host’s post-window completion allowance is now 120 seconds instead of 40, without extending the 30-second counter window. [Final harness build](../../final-harness-build.log) passes. This evidence-collection correction does not diagnose or resolve the renderer cost or focus ANRs.

The original pre-fix helper logs remain beside the verification index. New runs are justified by the reproduced completion timeout and identified idle wait, rather than used to hide either failure.

## Acceptance

Frame cost and focus-timeout acceptance remain open in [ISS-013](../../../../issues/ISS-013-renderer-dense-frame-cost.md) and [ISS-015](../../../../issues/ISS-015-classic-tablet-focus-anr.md). Dev requested [P-010](../../../../requirements/P-010-classic-performance-and-anr-diagnosis.md) on 2026-11-30; it proposes bounded causal diagnosis before a focused fix. No visual simplification, length cap, clock change or renderer redesign is introduced to improve these numbers.

These measurements do not identify CPU/GPU/allocation causes, establish API23 or physical/release performance, or close inherited M1/M3 coverage. Inspect actual per-run metadata and instrumentation success before treating a raw file as a completed sample.
