# T-010 findings — render-boundary finding; ANR/stall inconclusive

The API34 phone was initially usable and Dev confirmed Running Devices visibility.
Source `da46b2b` has unchanged application/toolchain content against `0a76380`;
installed debug/test APK SHA-256 values match [setup.json](setup.json).
No production or historical harness correction is selected.

## Hypothesis ledger (maximum two)

| ID | Leading hypothesis | Supporting / refuting evidence | Unknowns / discriminating attempt |
|---|---|---|---|
| H1 | Length-dependent app drawing and/or render work delays presentation; the owner need not be independently defective. | Supported at the render boundary by matched-probe short/long attempt 2. RenderThread flush p50 39.826/150.573ms, main `postAndWait` p50 32.209/115.587ms. Raw recent render-issue p50 42.37/155.74ms independently points to that boundary. Source audit finds per-frame geometry plus pose-cached fixed ribbons; the trace does not name a safe Kotlin-symbol change. | Attribution to allocation, a precise renderer method, actual GPU work or host scheduling remains unknown. No independent owner defect was demonstrated or excluded. No additional attempt justified after the no-fix decision. |
| H2 | Focus/system or instrumentation transitions can fail independently of ordinary play. | Two ordinary journeys issued inputs through the Home tap; arrival at Home remains unknown because both retained Home captures show PAUSED. Two focused lifecycle tests pass and all before/after phone health checks pass. Streamed attempt 2 of each retains the observed transition window without recorded central/kernel loss. Android's final last-ANR report says none since boot. | No destination-specific post-tap check was collected; a successful input command or valid PNG cannot establish Home arrival. Non-reproduction neither identifies a cause nor establishes independence/common cause. ISS-015/016 remain inconclusive. Initial ring trace loss prevents using attempt 1 as full entry/exit evidence. No shared-cause correction is justified. |

**Targeted final collection reservation (recorded before invocation):** Short/long attempt 2
both pass the native fixture with fresh movement/counters; their streamed traces
record no central-buffer/kernel loss. H1 is supported at the render/presentation
boundary: long RenderThread `flush commands` p50 150.573ms, short 39.826ms;
main `postAndWait` p50 115.587ms versus 32.209ms. Inclusive slices overlap and
are not sums or method profiles. Focus attempt 1 passes its test, but central-buffer
loss excludes instrumentation entry/exit; journey 1 also loses early events.
Reserved journey attempt 2 and focus attempt 2 with the current streamed trace
settings to preserve those transitions for H2. These cases remain open until those
attempts or a global stop. Both attempts subsequently ended; the journey's Home
arrival remains unverified. The matrix closed at
**2026-11-30T03:09:37.078067Z**. Each phone case's third slot remains unspent. No
production/historical harness fix is selected: the evidence identifies a render
boundary but does not demonstrate a smallest safe correction to an approved symbol.

## Current measurement and trace evidence

- [Short attempt 2](phone_short/02-diagnostic-4df7f0807c06/receipt.json): configured
  six-cell start grows to nine; 211 commits in 60.068s. [Trace analysis](phone_short/02-diagnostic-4df7f0807c06/trace-analysis.json)
  observes 29.726s of scheduler events, RenderThread 27.134s scheduled CPU, main
  7.862s; main accumulated 19.976s of inclusive `postAndWait` slices. These CPU
  totals span different guest cores; they must not be summed into one wall-time
  budget or treated as a host CPU profile.
- [Long attempt 2](phone_long/02-diagnostic-b5433f1b0c85/receipt.json): 96 grows to
  99; 148 commits in 60.131s. [Trace analysis](phone_long/02-diagnostic-b5433f1b0c85/trace-analysis.json)
  observes 29.683s, RenderThread 24.286s CPU, main 5.556s and two `hwuiTask`
  workers 9.253/8.880s. Long RenderThread records 13,850 `glTexSubImage2D encode`
  slices (inclusive total 8.043s); main `Record View#draw()` p50 25.846ms, versus
  5.535ms short. Render flush and main waiting dominate many observed frames.
  Nested slices overlap and contain descheduling/waits; encode labels describe
  emulator command work, not measured physical GPU execution.
- Main observed maximum runnable waits are 27.158ms short / 22.507ms long;
  RenderThread 13.038/18.291ms. Runnable pressure exists, but these observations
  do not explain multi-second focus timeouts. No custom owner tick trace/method
  profile was added, so exact owner scheduling/geometry/allocation attribution
  stays unknown. A restart/rerun was neither performed nor used as a diagnosis.
- Streamed [journey 2](phone_journey/02-diagnostic-be48ed27a099/trace-analysis.json)
  spans 44.783s and [focus 2](phone_focus/02-diagnostic-638509cbc678/trace-analysis.json)
  44.748s. Both have no recorded central-buffer/kernel loss. All traces list 35
  unavailable vendor graphics events (DPU/G2D/Mali/MDSS/SDE); this constrains GPU
  attribution even though the selected generic categories/scheduler are present.
- [Summary](summary.json) distinguishes full reset-window histograms/jank counts
  from the recent 119-frame buffers. Comparison is between lengths on one debug
  emulator with identical probes, not a speedup against historical untraced data.
  Seed/route and initial lengths are controlled, but fixture growth and host noise
  remain; one valid controlled window per length is not statistical certainty.

## Correction decision and next recommendation

**Zero persistent corrections.** No exact candidate symbol was selected, no
production/historical harness edit was attempted, and no after-fix result is
claimed. The observed render boundary alone does not show which smallest change
preserves ribbon quality, atlas head, history, wrapping and lifecycle while
reducing work. Therefore Step 5 is not applicable; no unverified candidate exists.
Unused third slots were released when the matrix closed, not used for speculative
optimizations. Active accounting is in [effort.json](effort.json).

Next proposed scope: preserve these current baselines and review a targeted
renderer investigation of path/atlas upload and fixed-ribbon reuse, with
method-level CPU/allocation evidence and unchanged visual/history guards before
selecting a correction. Physical/profileable-release corroboration needs an
available host and a separately reviewed procedure. Focus/transport investigation
should remain separate and capture an actual recurrence before claiming cause.
This recommendation is not approval for more work, a rendering redesign, reduced
quality, changed tick speed or issue closure.

## Collection findings and retained failures

- Short attempt 1 stopped before playback: a new collector guard expected a nonexistent unconditional instrumentation header. The full API34 activity dump omits the active-instrumentation section when empty. The [AOSP API34 implementation](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/android-14.0.0_r1/services/core/java/com/android/server/am/ActivityManagerService.java) prints `Active instrumentation` only for nonempty entries. The guard now requires a valid process dump and rejects an active section. This is new collection preparation, not a historical harness repair.
- Long attempt 1: the existing fixture passed, fresh final JSON/image were retained, but `dumpsys window windows` omitted `mCurrentFocus`. No foreground or controlled performance pass is inferred. Subsequent collection uses full `dumpsys window`.
- Journey attempt 1: the trace's 8192 KiB ftrace ring overwrote 52,625,408 bytes / 1,606 chunks. Ftrace CPU overrun/dropped counters are zero, which does not erase central-buffer loss. Trace attribution outside the retained suffix remains unknown. Future samples keep the approved buffer sizes and self-terminating duration, with 1s file streaming to avoid holding the whole recording in the ring. Current conversion uses Android Studio's already installed `traceconv.exe`; no toolchain/dependency was installed.
- Images are captured after commands, before a guaranteed next composed frame. `paused.png` in journey 1 still shows gameplay; the subsequent UI dump exposes RESUME and permits the actual resume action. Both journeys' `home.png` still show PAUSED. No destination-specific post-tap UI dump exists, so Home arrival is unknown, not a demonstrated app navigation failure. Filenames do not establish overlay or destination state. [Latest offline interpretation](review-fixes/validation.json) preserves that distinction.
- Dev authorized the [subsequent review corrections](review-fixes/README.md): 38 offline tests pass, original artifacts remain unchanged, and stricter counter/trace/profile checks preserve the accepted playback finding. The collector now confirms Home controls within a bounded observation before recording future Home arrival; this guard is tested offline, not represented as a new native attempt.

## Limits / fix decision

The approved 120 active minutes, eight cases, three attempts per case, two hypotheses
and one persistent correction remain binding. Current preparation failures count;
no automatic retries. Tablet is unavailable (only emulator-5554 is connected).
ISS-013/015/016 and inherited acceptance remain open.
