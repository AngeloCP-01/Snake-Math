# T-014 Measure the Classic upload stall and static board cost on Vivo

**Owner:** Dev, with Codex implementation · **Created:** 2026-12-05 · **Source:** [P-014](P-014-vivo-renderer-upload-investigation.md), agreed by Dev on 2026-12-05, and [DD-025](../decisions/DD-025-vivo-renderer-investigation-scope.md).

**Approval:** T-014 approved separately on 2026-12-05 by Dev, who answered “yes” to T-014 approval and inline `sol-high` execution in a new Session B. Implementation, verification builds and captures belong to that session.

**Complexity and selected execution:** Complex. Physical trace qualification, render-thread attribution and controlled changes on a shared renderer require `sol-high`. Dev selected inline execution in a new Session B. Session A local configuration specifies `gpt-6.2-sol` with high reasoning. The live runtime ID and effort were unavailable. Superpowers 7.0.1 planning and Session B skill files were verified locally readable at `C:/Users/ThinkPad/.codex/plugins/cache/openai-curated-remote/superpowers/7.0.1/skills/`.

**Session B handoff:** Read the tracker and linked records. Verify task approval, the execution profile, the pending tree and evidence hashes. Use `executing-plans`, `test-driven-development` and `verification-before-completion`, and use `systematic-debugging` for failures. Start with the debug selection contract and a failing test, then qualify the exact app and companion APK pair on API 34 before using the Vivo budget.

## Requirement

Deliver a longer Vivo Y04 baseline and determine whether isolated Classic draw operations change the recurring texture-upload stall when it can be matched across conditions. Independently measure whether retaining static board draw commands reduces routine recording cost, and deliver reproducible evidence and a recommendation for each completed comparison.

## Steps

1. **Preserve the inputs.** Record branch, HEAD, tracked diff and untracked work before editing. Verify all three `docs/trace/cpu-perfetto-*.trace` SHA-256 values and record the expected hashes in the new evidence folder. Cross-check the earlier artifacts against [T-013 preservation](../verification/T-013/receipts/preservation-final.json) and [APK identities](../verification/T-013/receipts/apk-identities.json). Preserve the T-011 through T-013 work and all capture outputs. Use new T-014 run IDs and an ignored `local/` evidence directory. Mark T-014 in progress when implementation begins.
2. **Implement one debug selection seam test first.** In `ClassicRendererOptionsTest`, assert that a missing or unknown mode resolves to the reference and that each allowed mode maps to the exact option set below. In `ClassicRendererExperimentTest`, exercise the real Activity launch with an opt-in mode and a normal launch and verify run/mode identity. Run the focused JVM test for the failing case, then implement the seam. Use `ClassicRendererOptions` in the shared renderer and `WithClassicRendererExperiment(intent: Intent, content: @Composable () -> Unit)` in the debug and release source sets. Wrap the existing `MainActivity` content so either ordinary play or the companion can launch the same debug APK with `smRendererMode` and `smRunId` extras. Scope the option snapshot to the launched content and Classic board. Release ignores extras and renders the reference. Keep the same geometry preparation and bounds in all arms. Use trace-enabled run/mode identity and a static recording marker in both board layouts. Keep T-012/T-013 marker names and fields intact. Rerun the focused tests.

   | Debug mode | Shading draw calls | Body silhouette clip | Head bitmap draw | Static board recording |
   | --- | --- | --- | --- | --- |
   | `reference` | On | On | On | Original |
   | `flat_clipped` | Off | On | On | Original |
   | `flat_unclipped` | Off | Off | On | Original |
   | `shaded_unclipped` | On | Off | On | Original |
   | `flat_unclipped_no_head` | Off | Off | Off | Original |
   | `retained_board` | On | On | On | Retained |

   Split the existing static draw commands into one shared draw block for both board paths. Put the experimental layer entry point in the debug source set. In `retained_board`, place the shared block in its own Compose `graphicsLayer` with default compositing, opaque alpha and no effects. Key its inputs to measured size, profile and styling, and keep pose and phase reads in the moving draw. Verify that the static block records once per unchanged layout during movement and records again after a layout or style change. The full renderer path preserves the same clipping, art order, board description and gesture surface. [Compose graphics modifiers](https://developer.android.com/develop/ui/compose/graphics/draw/modifiers)

3. **Create the long replay and trace collector.** Add opt-in `ClassicRendererTraceTest#productionRendererTraceFixture` with arguments `smRendererMode`, `smRunId` and `smRunSeconds`. Reuse the real `ClassicGameRoute`, `GameViewModel`, foreground owner and `SystemClock` following the existing companion pattern. On the 12×16 phone board start at `(6,11)` through `(6,3)` followed by `(5,3)` and `(4,3)`, head first. Fix the apple at `(0,8)`, make the first turn DOWN and let the snake continue straight DOWN through repeated wraps. Assert the ordered start, 11 cells, zero growth, DOWN commits wrapping at row 15 and the 240 ms configured interval. Verify actual one-copy interior and two-copy seam-spanning windows before using this route as a control. Label boundary-crossing commits separately. The replay checks gameplay state, while the trace establishes display exposure. Use a readiness/start gate and persist success and failure receipts once an attempt is claimed, including failures before movement. Confirm ordinary play uses normal navigation, three-cell starts and swipes. Keep the earlier companion fixtures intact.

4. **Qualify capture and analysis on API 34.** Derive `vivo-trace.pbtxt`, `capture.py` and `frames.sql` in the new evidence folder from the T-012/T-013 tooling. Provide `capture.py <serial> <run-id> <mode> <replay|ordinary> <seconds>` with bounded subprocesses, one foreground writer, unique output paths and receipts for both scenarios. Check the recorder is collecting before the start gate or the cold launch. Confirm trace completeness in a short smoke, then qualify a 60-second measurement chunk as the starting point for long captures. Adjust chunk size using trace coverage, buffer health and storage evidence before matched runs. Keep settings fixed within each pair, record any uncovered portion and count only healthy spans. Combine chunks from the same run without joining presentation gaps across chunk boundaries. Test failure paths for wrong run/mode, dropped or missing tokens, zero eligible exposure and absent failure receipts. Use the existing health query and audit both presented and unpresented token candidates, including the following pose. Create `analyze.py <run-folder>` to preserve eligibility rows and emit run-level metrics from the query outputs.

5. **Build and verify the exact artifacts.** Run the build and affected native commands below on the approved API 34 Studio emulator. Record app, companion and release APK SHA-256 values, source identity, commands and results in the receipts. Inspect the release with the T-012 procedure adapted in T-014 for the new selector, markers, fixture and debug-only layer entry point. Use debug and companion artifacts as positive controls. On API 34 check the mode recorded in trace and in the fixture receipt for each measured path, valid app-to-display association and one- and two-copy DOWN examples in the reference. For `retained_board`, compare same-size frames against the reference at fixed phases in ready, straight, turn and seam poses, and check resize or profile invalidation. Confirm the presentation contract and run Classic input and lifecycle regressions. If a required gate fails, use its native result and diagnostics to resolve it before spending Vivo time. If an emulator cannot be verified, record the blocker and keep the affected check open.

6. **Collect the Vivo reference and eligible upload comparisons.** Start the 120-minute active device clock at Vivo setup. Cap setup, baseline and conditional stall work at 95 minutes and protect 25 minutes for Step 7. Record started attempts, actual time and failures. Verify the identified app and companion APKs, existing app data retention, Vivo Y04 identity, trace source, display mode, device temperature or thermal status, and activity readiness. Use Studio’s visible device workflow where applicable and the verified ADB Perfetto path if Profiler controls are unavailable. Aim for three independent runs of three qualifying minutes per measured condition. Start with the exact 11-cell route and collect independent ordinary play in the 10–12-cell band around score 80 when Dev is available. Begin cold captures before process launch and report first use separately from warmed play. Keep actual session, pose, route, length and copy count in each stratum. Separate straight DOWN seam spans, interior controls and head crossings. If an eligible signature recurs in the matched reference, compare in this order.

   - Compare `reference` with `flat_clipped` to isolate ribbon submissions. Then compare `flat_clipped` with `flat_unclipped` to isolate the silhouette clip if the flat reference still reproduces the waits. If it goes quiet, compare `reference` with `shaded_unclipped` within the same budget to test the clip with the original ribbon workload. Keep the same ribbon draws and report any changed pixel coverage in that diagnostic pair.
   - Compare `flat_unclipped` with `flat_unclipped_no_head` only if the upload signature persists with the simplified body. Hold the prepared bitmap, destination geometry and copy bounds fixed. If the budget or exposure prevents a matched comparison, record the limit.
   - Use comparable exposure and repeated runs, restoring the starting mode of each pair to check drift. Ordinary play can supply a matched comparison only if Dev is available and length, motion context, copy count and cold/warm exposure are comparable. A quiet baseline or unmatched recurrence ends stall attribution as inconclusive and proceeds to Step 7.

7. **Measure the static board independently.** Use the protected 25 minutes to compare `reference` and `retained_board` with the full snake renderer in both arms and the same controlled game route, trace configuration and display settings. Aim for three matched runs of three qualifying active minutes per arm. Use repeated paired order with a restored reference. Compare static recording counts and p95 `Record View#draw` durations across runs, and check presentation-gap p95/p99 and frame deadline misses. Recommend the layer for later review only if static recording is reduced, the p95 recording improvement is consistent and exceeds reference run-to-run variation, routine pacing holds and the visual and gameplay checks pass. Record incomplete or inconclusive results when coverage is insufficient.

8. **Analyze and deliver bounded conclusions.** For each run report qualifying time, gap p50/p95/p99 and maximum, counts and rates over 100 ms and 500 ms, and deadline overruns. Use actual display presentations to calculate gaps and report any gap whose cause cannot be associated. Count the upload signature when a presentation gap exceeds 500 ms and an upload slice on the associated RenderThread frame covers more than half the gap. Record upload duration and thread state, `Record View#draw`, `postAndWait`, buffer waits including `dequeueBuffer` and swap, and SurfaceFlinger timing. Report dropped, ambiguous and unmatched tokens explicitly and keep all attempt outcomes. Exclude intentional pauses, setup and resets. Keep stalls in active elapsed time. Only recommend a stall-related change for later production review when repeated matched runs show a lower rate or shorter duration and the signature returns with the restored reference. Explain any evidence of a particular draw operation without inferring texture identity from upload size. Report visual equivalence, normal pacing and input evidence required of a production candidate. Update the tracker, issue, task and worklog with actual scope and limits. Keep ISS-013 open and recheck the preservation hashes.

### Verification commands

Run from the repo root in Session B. The collector, analysis and extended isolation script below are T-014 deliverables.

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests '*ClassicRendererOptionsTest' --console=plain
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug :app:assembleRelease --console=plain
python -m unittest discover -s docs/verification/T-014 -p 'test_*.py'
python docs/verification/T-014/inspect_release.py
```

Use the verified API 34 serial and newly identified APK pair. Run the same snapshot and pose checks through the reference and retained-board variants. A passing ordinary run includes the expected skips for opt-in fixtures.

```powershell
adb -s $serial install -r $appApk
adb -s $serial install -r $companionApk
$classes = 'com.acp.snakemath.core.ui.drawing.GameBoardTest,com.acp.snakemath.feature.classic.ClassicGestureTest,com.acp.snakemath.feature.classic.ClassicGameScreenTest,com.acp.snakemath.feature.classic.ClassicGameLifecycleTest,com.acp.snakemath.feature.classic.ClassicRendererExperimentTest,com.acp.snakemath.feature.classic.ClassicRendererTraceTest'
adb -s $serial shell am instrument -w -r -e class $classes com.acp.snakemath.test/androidx.test.runner.AndroidJUnitRunner
python docs/verification/T-014/capture.py $serial t014-api34-reference reference replay 17
trace_processor_shell query --full-sort --format csv -f docs/verification/T-014/frames.sql $trace
trace_processor_shell query --full-sort --format csv -f docs/verification/T-012/trace-health.sql $trace
python docs/verification/T-014/analyze.py $runFolder
```

### Review focus

- Unknown or stale launch extras fall back to the reference and cannot produce an eligible run claiming another mode. Pin the option mapping and launch identity in Step 2 tests.
- The exact 11-cell route can yield a different copy count at a phase boundary. Require actual marker and displayed-pose evidence for both control windows in Steps 3 and 5.
- An interrupted run can leave old readiness files or enough good tokens to mask missing frames. Exercise the unique run claim, early failure receipt, stale marker rejection and incomplete token association in Steps 3 and 4.
- A layer that records only once can still show a stale board after a size or style change. Assert rebuilt static recording and matching rendered geometry in Steps 2 and 5.
- A long wait can straddle a trace edge. Use replayed analysis inputs to verify chunk boundaries never create artificial long gaps and lost or unmatched frames remain visible in the disposition in Step 4.

## Definition of done

- [x] Build, JVM and lint results, release isolation and API 34 smoke and affected native results have receipts for the exact artifacts. The reference retains the approved visual and play contract. [Qualification](../verification/T-014/receipts/api34-qualification.json)
- [x] The reference has healthy longer native trace evidence on the Vivo with one- and two-copy spans at 11 cells, boundary crossings reported separately, and ordinary 10–12-cell exposure or an explicit availability and coverage limit. Cold first use and warmed observations are identifiable. [Reference and ordinary-play evidence](../verification/T-014/findings.md)
- [x] For eligible body and head comparisons, the retained analysis proves one changed draw operation per pair and shows matched exposure, frame health, timing distributions and wait evidence. Each skipped or incomplete stage has a reason, including a quiet or unmatched baseline. [Comparison disposition](../verification/T-014/findings.md#controlled-11-cell-reference)
- [ ] The static-board A/B uses the full renderer in both arms, checks command recording and routine frame timing, and records parity and invalidation checks. The six captures and native parity checks are recorded, with partial exposure after excluding chunks with systrace parse errors. [Static comparison](../verification/T-014/findings.md#static-board-on-vivo)
- [x] Evidence includes APK/source identities, run and attempt records, budgets, episode counts and waits, reviewed recommendations and a fresh hash check for all three manual traces and the retained artifacts. The issue and worklog agree with the verified result. [Verification index](../verification/T-014/README.md), [hash recheck](../verification/T-014/receipts/preservation-recheck.json), [worklog](../worklog/T-014-2026-12-08.md)

## Existing behaviour that must not change

- Classic’s 240 ms logical cadence, interpolation, three-cell starting and retry poses, first-swipe start, two-turn queue, reversal rejection, pause/resume, scoring, apples, collisions and wrap rules.
- The reference and release use the approved continuous route, taper, shading, spots, shadow, feathered atlas head, rectangular board clip and layer order. The static experiment retains the same art, gesture surface and semantics.
- Existing Home and MDAS behavior, tracing contracts used by T-012/T-013, and prior evidence and uncommitted work.

## Files and lines that matter

- `app/src/main/java/com/acp/snakemath/app/MainActivity.kt` — existing content entry point for the variant-specific wrapper.
- `app/src/main/java/com/acp/snakemath/core/ui/drawing/GameBoard.kt:25` and `SnakeDrawing.kt:92` in the same directory — shared draw operations and option application. Create `ClassicRendererOptions.kt` beside them.
- Create `app/src/debug/java/com/acp/snakemath/core/ui/drawing/ClassicRendererExperiment.kt` and the same path under `app/src/release/` for the opt-in provider and inert release wrapper. Keep the existing `ClassicTrace` contract.
- Create `app/src/testDebug/java/com/acp/snakemath/core/ui/drawing/ClassicRendererOptionsTest.kt` and `app/src/androidTest/java/com/acp/snakemath/feature/classic/ClassicRendererExperimentTest.kt` and `ClassicRendererTraceTest.kt`. Reference `ClassicEdgeTraceTest.kt` in the same package and `app/src/main/java/com/acp/snakemath/feature/game/ClassicGameRoute.kt` and `GameViewModel.kt` for the current owner and route.
- Create `docs/verification/T-014/.gitignore`, `README.md`, `capture.py`, `vivo-trace.pbtxt`, `frames.sql`, `analyze.py`, `test_analysis.py`, `inspect_release.py`, `attempts.json`, `findings.md` and `receipts/`. Store bulk traces and APKs in `local/`. Reuse the earlier evidence tooling without editing it.
- Update `docs/task-tracker.md`, this task and `docs/issues/ISS-013-renderer-dense-frame-cost.md` after measurement. Create `docs/worklog/T-014-YYYY-MM-DD.md` from the worklog template.

## Reference

[ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md), [P-014](P-014-vivo-renderer-upload-investigation.md), [DD-025](../decisions/DD-025-vivo-renderer-investigation-scope.md), [DD-017](../decisions/DD-017-native-renderer-presentation-contract.md), [approved phone wrap capture](../verification/T-008/captures/phone-corner-wrap-i0-p0.5.png), [renderer research](../research/android-classic-rendering-performance.md), [T-012 retest tooling](../verification/T-012/retest.md), [T-013 findings](../verification/T-013/findings.md) and [T-013 review](../verification/T-013/review.md).

## Two-axis replay addendum

Dev requested a 160+ score equivalent with turns and repeated wraps and approved adding the diagnostic in this session on 2026-12-08. [DD-026](../decisions/DD-026-two-axis-dense-vivo-replay.md)

1. Add a test-first 32-cell course in the companion. Assert two laps through the real engine with four turns, two horizontal wraps and two vertical wraps per lap, an unchanged apple, and no growth or collision. Pin the turn and wrap steps where the planned direction changes on or immediately after the seam.
2. Select it explicitly with `smReplayRoute=two_axis_wrap` and expose the same choice via `capture.py --replay-route two_axis_wrap`. Verify the route, length, run identity, turns, wraps, and active trace exposure in the replay and analysis receipts. Keep the existing 11-cell route as the default.
3. Build and hash the new companion separately. Qualify the exact pair on API 34 with the course test, the new capture and app-to-display association. Retain the original pair and continue its separate static-board comparison.
4. After the static-board runs, capture the new controlled reference on the Vivo with the qualified seven-second chunks and report attributable and unmatched gaps, by direction, turn, copy count and length. Record any additional comparison only when it matches the new reference and fits the remaining approved device budget.

The 32-cell course, API 34 qualification, repeated Vivo reference, two shading comparisons and restored reference have separate receipts. The captures used 71.08 active Vivo minutes across T-014, including 23.22 minutes for the static-board work. The comparison remains diagnostic. [32-cell findings](../verification/T-014/findings.md#32-cell-shading-comparison-on-vivo), [budget](../verification/T-014/receipts/vivo-budget.json)

## Out of scope

- Production promotion, permanent performance fixes, changed art or rules, new dependencies, forced offscreen board textures, a separate surface or GL renderer, MDAS expansion, broad device or release performance acceptance, and rerunning T-011 through T-013 matrices.
- Product or diagnostic code, builds, device captures and committing changes during Session A.
