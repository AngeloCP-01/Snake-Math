# T-015 Test off-board shading skips in Classic on Vivo

**Owner:** Dev, with Codex implementation · **Created:** 2026-12-12 · **Source:** [P-015](P-015-vivo-visible-shading.md), agreed by Dev on 2026-12-12, and [DD-027](../decisions/DD-027-vivo-visible-shading.md).

**Approval:** Dev separately approved T-015 on 2026-12-12 by answering “yes” to the task and recommended execution profile. Implementation and device captures belong in a new Session B.

**Complexity and selected execution:** Complex. Wrap geometry, exact pixel parity, input timing and trace attribution interact. Dev selected inline `sol-high` in a new Session B. Session A followed the [Astra High handoff](../verification/T-014/handoff.md). Local configuration selects `gpt-6.3-astra` high. Live ID and effort are unverified. The read-only proposal review requested `gpt-6.3-astra` high and clarified the dense real-swipe coverage requirement. Superpowers 7.1.0 planning and required Session B skill files were readable at `C:/Users/ThinkPad/.codex/plugins/cache/openai-curated-remote/superpowers/7.1.0/skills/`.

**Session B handoff:** Verify the selected Sol model and high reasoning in the new session. Preserve this pending checkout and verify the archived pairs in Step 1 before edits. Start the first test cycle with the Step 2 mode assertion and the focused `ClassicRendererOptionsTest` command under [Verification commands](#verification-commands). Qualify the exact builds on API 34 before spending the 60-minute Vivo budget. Leave production rendering unchanged.

## Requirement

Determine whether skipping wholly invisible groups of shading paths can smooth 32-cell Classic play on the Vivo Y04 while preserving every visible pixel. Report the effect of the silhouette clip, upload-associated freezes, other stalls and actual swipe response separately, including any gaps in coverage.

## Steps

Use the existing Kotlin renderer, debug and release source sets, companion replay and local Perfetto analysis. Work test-first within each step. Record the failing check before changing behavior and its passing rerun afterward. Keep all results in T-015.

1. **Preserve the baseline.** In a new Session B verify approval, model and local skills. Read [the tracker](../task-tracker.md), P-015, DD-027, [DD-017](../decisions/DD-017-native-renderer-presentation-contract.md), [DD-026](../decisions/DD-026-two-axis-dense-vivo-replay.md), [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md) and [ISS-022](../issues/ISS-022-vivo-trace-slice-depth.md). Use `executing-plans`, `test-driven-development`, `verification-before-completion` and `systematic-debugging` for failures. On `feature/t011-renderer-performance` verify HEAD against `ac44a7dd088e1546ea3b9fb935df0ed3cc75be51`, account for drift and snapshot tracked and untracked inputs before editing. Recheck [preservation](../verification/T-014/receipts/preservation-recheck.json), the original three manual traces, [measured APKs](../verification/T-014/receipts/two-axis-apk-identities.json), [guard APKs](../verification/T-014/receipts/stale-launch-apk-identities.json) and source of the archived swap trace. Never overwrite earlier receipts. Mark the task in progress when work begins.

2. **Prove mode selection.** Add `visibleShadingKeepsBothClipsAndAllArt` to `ClassicRendererOptionsTest`. Expect `ClassicRendererOptions.Reference.copy(mode = "visible_shading", cullShading = true)` for that mode alone. Start by asserting the new mode name against the existing resolver to obtain a behavioral failure. Append a default-false flag, use the existing debug resolver and test a new Activity launch with a valid, absent and malformed ID followed by a normal launch. Only valid Classic experiments may select it. Keep all original modes and the archived fixture protocol.

3. **Prove conservative visibility.** In `ShadingVisibilityTest`, pin the cases below before wiring the candidate into drawing. Represent each group's possible ink in unwrapped cell coordinates. Use a debug helper `shadingBounds(sections: List<BodySection>): BoardRect?` and `mayTouchBoard(bounds: BoardRect?, translation: RoutePoint, board: BoardSize, cellPx: Double): Boolean`. For the current bands enclose each sample with radius at least `abs(radius) * 1.006`, covering the outer band overlap, and bound the connecting segments. Compute the fixed bound once per pose and moving bounds once per changed geometry. Use the renderer's actual translated coordinates and cell scale, including at least one pixel for antialiasing plus float rounding uncertainty. Preserve equality at any boundary. Unknown bounds, invalid scale or unresolved precision must draw. An empty group can be skipped by explicit section count. Keep the release path free of bound preparation.

   | Test | Required result |
   |---|---|
   | `translatedEdgeAndCornerRemainVisible` | On a 12 × 16 grid at 20 px per cell, left 24.04 translated by −12 still draws. Left 24.2 translated by −12 can be skipped for a small finite group. Mirror all edges, corners, fractional scales and 20 × 16. |
   | `movingGroupNeedsTwoMisses` | Head-only or tail-only intersection keeps all 28 combined paths. Two misses skip 28. Middle visibility is independent. |
   | `uncertainOrChangingBoundsStaySafe` | NaN, uncertain rounding and zero scale draw. A short snake with empty middle keeps the moving group. Growth, a stationary tail, changing phase and resize cannot reuse stale decisions. |

4. **Verify the actual draws.** Pass the same translation used by `GameBoard` into the body call, keeping all copies and the shadow → body → apples → head order. In `SnakeDrawing.body`, guard only the existing fixed and moving path calls inside their original color loop. Do not reorder, split or rebuild paths. Keep base fill, silhouette clip, spots and rectangular clip. Use variant-specific helpers for debug decisions and inert release defaults. Record one aggregate debug fact per traced board draw in both new modes with attempted, submitted and skipped counts for each group, tied to the parent draw. Check submitted + skipped = 28 × copies per group on the dense route. Never infer work executed by the GPU from these counts.

   Extend `ClassicRendererExperimentTest` with `visibleShadingMatchesReferenceAcrossSeams` and `fourCopyDownSkipsAtLeastOneGroup`. Use identically sized and positioned fixed boards, matching run selection and the existing replay course. Compare every board pixel for READY, three cells, straight travel, growth, turns, both crossing axes and corner wraps including partial head and tail crossings. Sample phases 0, 0.35, 0.5 and 1 where applicable and repeat after resize. Include apple overlap and unchanged semantics. Require zero differing pixels and an observed drop from 224 on at least one four-copy straight DOWN draw. If no group is eliminated, report that result and omit the candidate Vivo runs.

5. **Measure response without changing play.** Add debug-only trace facts at swipe recognition and the synchronous owner outcome, with inert release hooks. Keep the existing callback and engine decisions. Associate by process, run, session, ordered input, current head ordinal, direction, length and prior queue depth. Track rejection and READY separately. In `ClassicTraceFactsTest`, pin a running move at ordinal 40 with queue depths 0 and 1 to affected plan ordinals 41 and 42 respectively. A rejected reversal or full queue yields no planned response. Use existing plan, commit, pose and display tokens for confirmation. Exercise two accepted turns, rejection, background pause and restart with native gesture/lifecycle tests. Direct replay calls have no swipe origin and must never count as real input.

6. **Qualify analysis offline.** Adapt [T-014 tooling](../verification/T-014/README.md) under the new evidence directory. Keep the on-device `files/t014/<runId>` fixture interface for both APK pairs, fresh IDs up to 32 characters, one writer per device and independent failure receipts. Retain original frame and trace health checks. Require attempt, installed hashes, run, mode, course and replay receipt agreement. For ordinary play use all lengths, with 19+ filtered separately. Export the new per-draw counts, input events and move facts. Record raw coverage, parse-clean coverage, rejected rows and uncovered tails. Use a per-attempt manifest with immutable role and build identity before capture.

   - In `test_analysis.py`, reject mixed APK pairs, stale launches, missing replay results, duplicate or ambiguous tokens and wrong routes. Never bridge trace chunks, sessions, pauses or resets. Exclude reported loss and unlocated depth limits, truncate before located limits, and exclude chunks with parse errors from primary metrics. Test a missing boundary plan as unknown crossing.
   - In `test_comparison.py`, a 500 ms gap or exactly half-overlap fails the upload predicate. An upload spanning 301 ms of a 600 ms gap on the associated frame passes. Pick greatest actual overlap. A 1.73-second swap without overlapping upload remains a freeze. Test the 25-second cutoff with a straddling whole gap and insufficient coverage, quiet restored control and one failed candidate repeat.
   - Test real input joins using the Step 5 ordinals. Match the first affected presented turn using the same direction and pose, with a unique app/display association. Count missing matches explicitly. Check the first presentation of each committed ordinal and consecutive commit deltas separately from the nominal 240 ms interval.
   - Rehearse against copies of the [archived comparison](../verification/T-014/receipts/32-cell-shading-comparison.json) inputs in T-015 local storage. Reproduce eight reference upload signatures across the three references and zero across the flat runs. Audit [frame 52203767](../verification/T-014/receipts/32-cell-flat-02-swap-overlap.csv) through display 52203921 and distinguish the following UI wait. Inspect swap, queue/dequeue, available fences, scheduler wakeups, [sleep time](../verification/T-014/receipts/32-cell-flat-02-swap-thread-states.csv) and SurfaceFlinger. Record unsupported links as unknown.

7. **Qualify each pair on API 34.** Build and hash new debug, companion and release artifacts with their input manifest. Check release isolation against positive debug and companion controls. Use a Studio-visible API 34 device, following [the emulator workflow](../../AGENTS.md#emulator-workflow). Verify installed base hashes after each pair change. On the archived measured pair smoke reference and shaded_unclipped. On the new guarded pair run affected native tests, reference and visible_shading smokes, counts, pixel checks and an ordinary gesture trace. Verify a full 42-move lap, both axes, turn and crossing markers, mode identity, eligible display joins and input timing. The diagnostic can spill outside the silhouette and cannot pass as a visual candidate. Reject any candidate pixel difference. Keep device failures separate from check failures.

8. **Measure on the Vivo Y04.** Start the 60-minute active wall-time ledger at device setup, including installs, tests, pulls and retries. Reserve 12 minutes for ordinary play if a player is available. Verify 60 Hz, foreground state, identical course, battery and thermal context, hashes and launch identity per run. Use fresh IDs and log unsuccessful runs too. Do not combine pairs. On the new pair repeat the fixed board parity check on Vivo before timed candidate runs. Stop at the cap. Never retry solely to discard a slow run.

   | Order | Pair | Modes and exposure |
   |---|---|---|
   | 1–3 | T-014 measured | reference → shaded_unclipped → reference |
   | 4–7 | T-015 qualified | reference → visible_shading → visible_shading → reference |
   | Ordinary | T-015 qualified | reference and visible_shading with a player, aiming for 32 cells, recording lengths, queue depths and actual swipes |

   For each replay request 215 active seconds, 32 cells, `two_axis_wrap`, 240 ms and seven-second chunks. Require ≥100 eligible parse-clean seconds, ≥25 straight DOWN four-copy seconds excluding crossings, turns and both wrap axes represented in every run. Match the first 25 qualifying DOWN seconds chronologically, keeping the entire last gap. Report actual denominators and complete eligible runs too. Keep turns, horizontal and vertical head crossings, overlaps and unknowns identifiable. A quiet clip probe still permits the independent candidate comparison. A failed prerequisite or shortfall leaves that result partial or inconclusive.

9. **Evaluate and hand off.** Compare each arm against both of its own controls. Report gap p50/p95/p99/max, counts and rates above 100 and 500 ms per eligible minute, missed deadlines, recording times, counts of shading submissions, upload signatures and categorized waits. Use the [agreed gates](P-015-vivo-visible-shading.md#7-how-we-will-know-it-works) independently. Include every broader or ordinary freeze. Distinguish a single clip probe from replicated evidence. For real swipes report recognition → acceptance, affected plan and first displayed turn, plus commit metrics, counts, median, p95 and worst, with sparse samples flagged. Report unmatched and rejected events. Recheck preservation, record limitations and link receipts in the tracker, task, worklog and issue. A negative experiment is useful evidence. Keep unmet targets unchecked and withhold a promotion recommendation if any required evidence is missing, responsiveness reproducibly worsens or gameplay differs.

### Verification commands

Run from the repository root in Session B. Use the relevant focused command before and after each change. The T-015 tools below are deliverables. Require actual passing test summaries and zero build or lint errors. Record expected opt-in skips and unexpected warnings.

```powershell
git status --short --branch
git rev-parse HEAD
.\gradlew.bat :app:testDebugUnitTest --tests '*ClassicRendererOptionsTest' --console=plain
.\gradlew.bat :app:testDebugUnitTest --tests '*ShadingVisibilityTest' --tests '*ClassicTraceFactsTest' --console=plain
python -m unittest discover -s docs/verification/T-015 -p 'test_*.py'
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug :app:assembleRelease --console=plain
python docs/verification/T-015/inspect_release.py
```

Bind `$serial` to the verified device and `$appApk` and `$companionApk` to the paired archived paths. Install without clearing data. Run the class list on the new pair. On Vivo limit instrumentation to the visual and count checks in Step 8.

```powershell
adb -s $serial install -r $appApk
adb -s $serial install -r $companionApk
$classes = 'com.acp.snakemath.core.ui.drawing.GameBoardTest,com.acp.snakemath.feature.classic.ClassicGestureTest,com.acp.snakemath.feature.classic.ClassicGameScreenTest,com.acp.snakemath.feature.classic.ClassicGameLifecycleTest,com.acp.snakemath.feature.classic.ClassicRendererExperimentTest,com.acp.snakemath.feature.classic.ClassicRendererReplayCourseTest,com.acp.snakemath.feature.classic.ClassicRendererTraceTest'
adb -s $serial shell am instrument -w -r -e class $classes com.acp.snakemath.test/androidx.test.runner.AndroidJUnitRunner
```

Use one capture command per fresh `$runId` and `$mode` from the table. Set `$seconds` to 30 for API 34 smoke, 215 for Vivo replay or a duration within the remaining ordinary budget. Analyze the capture in `local/<runId>/`, export small receipts and summaries to `receipts/<runId>/`, then compare the registered set. Use the verified T-014 Trace Processor or record the replacement identity.

```powershell
$toolsDir = 'docs/verification/T-015'
python "$toolsDir/capture.py" $serial $runId $mode replay $seconds --chunk-seconds 7 --replay-route two_axis_wrap
# For ordinary play use this command instead of replay with its own fresh ID.
python "$toolsDir/capture.py" $serial $runId $mode ordinary $seconds --chunk-seconds 7
python "$toolsDir/analyze.py" "$toolsDir/local/$runId"
python "$toolsDir/compare.py" "$toolsDir/attempts.json"
git diff --check
```

### Review focus

- A translated end grazes the corner at a fractional cell size. Steps 3–4 retain the edge and compare pixels.
- A combined path has just one visible end. Steps 3–4 keep both subpaths in one submission.
- A launch falls back silently or uses the wrong build. Steps 2, 6 and 7 reject its measurement.
- An input queued behind another turn is credited to an earlier frame. Steps 5–6 require the affected ordinal and unique presentation.
- An unmatched chunk tail or unrelated swap makes a run appear smooth. Steps 6–9 expose lost coverage and count non-upload freezes.

## Definition of done

- [x] Pending files, traces and archived APKs accounted for before and after. New artifact hashes, build, JVM, offline, lint, release isolation and API 34 results retained.
- [ ] Both devices show zero candidate board pixel differences on the fixed poses. A four-copy DOWN draw submits fewer than 224 shading paths, with the reference still at 224. All preserved behavior checks pass.
- [ ] The three clip and four candidate comparison runs meet Step 8’s exposure, identity, order and device-time rules. Separate real-player results include ≥10 traceable accepted turns per mode at ≥19 cells with comparable lengths and queue depths.
- [ ] Both eligible candidate runs individually reach p95 ≤50 ms, p99 ≤83.4 ms, fewer gaps over 100 ms per minute than each bracketing reference, and no eligible gaps over 500 ms across either run.
- [ ] Upload suppression supported by a matched signature in both new references and none in either candidate. Every gap over 500 ms assessed independently for swap and other waits. No reproducible responsiveness regression.
- [x] All attempts, exposure, coverage limits, original swap audit, separate conclusions and follow-up needs recorded. [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md) stays open for unresolved symptoms.

**Session B outcome (2026-12-12).** Partial. API 34 qualified both APK pairs. The three Vivo clip replays met exposure requirements. The candidate failed the Vivo exact pixel comparison, so the timed candidate and ordinary-play arms did not start. [Findings](../verification/T-015/findings.md), [worklog](../worklog/T-015-2026-12-12.md), [Vivo parity issue](../issues/ISS-023-vivo-visible-shading-pixel-parity.md)

## Existing behaviour that must not change

- Three-cell starts, 240 ms tick, first swipe, two valid queued turns, reversal rejection, pause/resume, retry, no catch-up, wrap, growth, scoring and collisions.
- Ordered shared route, interpolation, 28 bands, moving overlaps, taper, spots, shadow, atlas head, both clips, apple layering and board semantics. Preserve existing diagnostic modes, default and release rendering, Home and MDAS.

## Files and lines that matter

Paths under `app/src/<source set>/java/com/acp/snakemath/` use the prefixes below. Line references are pre-edit anchors.

- Edit `main/core/ui/drawing/ClassicRendererOptions.kt:3`, `GameBoard.kt:60–96` and `SnakeDrawing.kt:28–124` in that drawing package. Reuse `SnakeBodySections.kt:10–43`, `BoardGeometry.kt:7` and `SnakeGeometry.kt:115` unchanged.
- Edit `debug/core/ui/drawing/ClassicRendererExperiment.kt:25`. Create `debug/core/ui/drawing/ShadingVisibility.kt` and its inert `release/core/ui/drawing/ShadingVisibility.kt` counterpart. Extend `core/ui/drawing/ClassicTrace.kt` in debug and release plus `debug/core/ui/drawing/ClassicTraceFacts.kt`. Limit edits in `main/feature/game/BoardSwipeInput.kt:38` and `main/feature/game/GameViewModel.kt:45–57` to observational hooks.
- Under `testDebug/core/ui/drawing/` create `ShadingVisibilityTest.kt` and extend `ClassicRendererOptionsTest.kt` and `ClassicTraceFactsTest.kt`. Under `androidTest/feature/classic/` extend `ClassicRendererExperimentTest.kt:46` and `ClassicGestureTest.kt:24`. Reuse `ClassicRendererTraceTest.kt:37` and `ClassicRendererReplayCourse.kt`.
- Create `docs/verification/T-015/` with `.gitignore`, `README.md`, `capture.py`, `vivo-trace.pbtxt`, `analyze.py`, `frames.sql`, `events.sql`, `compare.py`, `test_analysis.py`, `test_comparison.py`, `inspect_release.py`, `attempts.json`, `findings.md`, `receipts/apk-identities.json`, per-run `receipts/<runId>/` and ignored `local/` for bulk inputs. Reuse T-012 trace health and T-014 tooling as read-only sources.
- Update this task, `docs/task-tracker.md`, `docs/issues/ISS-013-renderer-dense-frame-cost.md` and create `docs/worklog/T-015-YYYY-MM-DD.md` with the actual worklog date and full session accounting.

## Reference

[Primary phone corner-wrap image](../verification/T-008/captures/phone-corner-wrap-i0-p0.5.png). Preserve continuous shaded joins, visible taper, spots, head orientation, full playable corners and no seam shortcut. Use same-device reference renders for exact pixel checks. See [T-014 findings](../verification/T-014/findings.md) and [review](../verification/T-014/review.md) for comparison limits.

## Out of scope

Production promotion, simplifying visible art, new rendering backends, retained layers, static-board tuning, swap fixes, changing the game loop, gameplay or persistence, extra devices, publication and unrequested Git operations.
