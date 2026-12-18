# T-018 Measure Classic border wraps and test one supported fix

**Owner:** Dev with Codex · **Created:** 2026-12-13 · **Source:** [P-018](P-018-classic-wrap-responsiveness.md) agreed by Dev on 2026-12-13 and [DD-031](../decisions/DD-031-classic-wrap-responsiveness.md).

**Approved on 2026-12-13 by Dev.** After agreeing to P-018, Dev separately answered “YES” to T-018 and the recommended execution approach. Implementation starts in a new Session B.

**Complexity and routing.** Complex. Matching moving geometry to presented frames, attributing waits and restoring a physical phone under two time limits interact. Dev approved the current Codex model with high reasoning, inline TDD and one fresh independent read-only review of the comparison, safety checks and any candidate. The repository recommends `sol-high`. Confirm the runtime before starting. Session A used the authorized active GPT-6-based Codex model, exact ID and effort unknown. Local Superpowers 7.1.0 lives under `C:/Users/ThinkPad/.codex/plugins/cache/openai-curated-remote/superpowers/7.1.0/skills/`.

**Session B handoff.** Start with Step 1 on the pending checkout based on `main` at `87ce82c`. Preserve the tracker and the three planning records. Begin Step 2 with the [focused course test](#verification-commands). Qualify on Studio-visible API 34 before each Samsung visit. The second visit requires a supported Step 9 result. Vivo confirmation remains separate.

## Requirement

Determine whether a 32-cell Classic snake repeatedly moves less smoothly while crossing a border than on an identical interior route on Samsung SM-A366U. Only if a specific avoidable rendering cost meets [P-018 §7](P-018-classic-wrap-responsiveness.md#7-how-we-will-know-it-works), test one debug fix for pacing, exact appearance and real steering response.

## Steps

Use installed executing-plans, test-driven-development, systematic-debugging for failures and verification-before-completion. Save the first meaningful failure and passing rerun per behavior. Work in order. Each visit has its own immutable build identities, predeclared run order and results.

### A. Establish matched controls

1. **Preserve inputs.** Read the [tracker](../task-tracker.md), [T-017 handoff](../worklog/T-017-2026-12-13.md), [Samsung analysis](../verification/T-017/samsung-findings.md) and [publication notes](../trace/README.md#public-verification-records). Confirm merged baseline `87ce82c` is an ancestor, inspect current branch, working changes, index and build files. Snapshot current inputs including these pending documents. Work on a feature branch without dropping local edits. Verify the historical manifests needed for comparison and the published aliases. Preserve earlier evidence and ledgers. Mark in progress.

2. **Prove the course first.** Add a failing native test `ClassicRendererReplayCourseTest.matchedPlacementsPreserveEveryMove`. Use the existing course enumeration to demonstrate the four missing arguments before adding them. Exercise the real engine through initialization, the 32-move lead-in and at least two full 96-move laps. Assert 96 distinct cells, cardinal join, equal headings, turn flags and relative body positions at every move, a fixed off-route apple, no collisions or growth, score zero and unchanged cadence. Check these per-lap expectations from the original start.

   | Argument | Offset (x,y) | Crossings by one-based move | Committed poses clear / X only / Y only / both |
   |---|---|---|---|
   | `inside` | 0,0 | None | 96 / 0 / 0 / 0 |
   | `wrap_x` | 6,0 | 24 right, 72 left | 34 / 62 / 0 / 0 |
   | `wrap_y` | 0,8 | 48 down, 96 up | 34 / 0 / 62 / 0 |
   | `wrap_xy` | 6,8 | All four above | 0 / 34 / 34 / 28 |

3. **Implement one shared companion course.** Follow [the exact sweep](P-018-classic-wrap-responsiveness.md#one-route-in-four-positions). Translate the start (2,7), previous 31 cells and apple (0,0) modulo 12 × 16. Use UP as the heading into the start. Keep the owner's existing queued corner turns and 240 ms tick. In the native fixture and host validator replace the unconditional crossing requirement **for these four new arguments only** with exact expected crossing arrays through the final partial lap. Assert every plan and commit including the join. Preserve legacy `straight_down`, `two_axis_wrap` and their rejection tests. Record initial head ordinal, course, session, start state, turns, crossings by axis, commits and actual active time.

4. **Identify the work being repeated.** Test reference and opt-in launch guards, per-draw counts and release isolation before adding measurements. Reuse pose, draw, plan, commit, swipe and shading facts. Add a debug-only aggregate per board draw linked to the enclosing draw ID. Count actual route samples for spots, spot draws, head placements and repeated layer submissions. Measure relevant preparation and submission intervals separately from whole-board recording. Avoid per-spot trace events. Verify counts against independent fixture expectations and a one-copy control. No image writes or active parity probes during timing. A change in copy count by itself cannot identify the slow operation.

5. **Validate exposure offline with failing fixtures first.** Adapt T-017 under a new verification directory. Register fresh IDs, APK hashes, visit, role, mode, route and duration before collection. Reject reversed or mixed series, wrong phones, builds, roles, modes, failed or skipped fixtures, missing chunks, stale receipts and duplicate tokens. Retain the first valid run per slot. Record any failed attempt and replacement explicitly. Never replace a slow valid result.

   - For a plan at head ordinal H, derive the next move as `1 + ((H − initialHead) mod 96)`. The first 32 commits are lead-in. Match by original lap position after lead-in. Compare predicted heading, turn, crossing, length, session and destination with observed facts. Contradictions invalidate the run. Unknown positions stay unmatched.
   - Classify each axis independently. For crossing move k, flag approach k−1, crossing k, body k+1 through k+30, tail exit k+31 and recovery k+32, modulo 96. Record simultaneous states and actual copy transitions independently. Verify using engine cell histories including the previous lap. Never infer that a draw has a single copy from grid position alone.
   - Use parse-clean eligible presentations and unambiguous joins within a single chunk, process, session and pause interval. Keep [ISS-022](../issues/ISS-022-vivo-trace-slice-depth.md) health and depth checks. Reconcile selected and broader exposure. Require ≥224 commits, ≥45 eligible seconds after lead-in, all 96 positions and every phase in each enabled direction. Test 223 commits, 44.999 seconds, a missing position and lost exit coverage.
   - Preserve every eligible display gap. Exclude a draw from operation totals only with direct evidence that its enclosing draw continued beyond the trace boundary and no confirmed presentation. Test a proven cut, an ambiguous open slice, a missing token alone, a presented draw and a missing interior count. Only the first can be excluded. Retain unfiltered totals and the reason for every exclusion. Other missing counts block attribution and savings.

6. **Lock the decision rule before using the phone.** Test weighted rates, percentile boundaries, pass order and mixed outcomes. For each placement and pass, give each of the 96 positions equal mass. Within each position weight each eligible gap equally for percentiles. Use the first value reaching the percentile. Average the 96 per-position event rates per eligible minute. Also report unweighted whole-run figures, included and missing seconds, p50/p95/p99/max, overrun counts and counts and rates strictly above 100 and 500 ms. Show associated recording, commit, main-thread, upload, swap and unknown waits separately. No summing overlapping waits.

   Compare each placement with its same-pass interior. A trigger requires the **same metric in both passes** at least 1,000/60 ms higher for p95 or at least 2 additional gaps above 100 ms per minute. Compare unrounded values. Require a corresponding increase in measured repeated work and time on the affected positions in both passes. Preserve counterexamples. Rank supported placements by the smaller of the two excess long-gap rates, then smaller repeated p95 excess, then X, Y, XY. Record both triggers if both qualify. Test ties, different winning metrics, quiet controls and waits without attributable work.

### B. Protect the phone and run the diagnosis

7. **Prove safety offline.** Test the single-writer lock, restart and disconnect accounting, separate deadlines, wrong serial or model, absent backups, failed install, timeout, missing player, unexpected refresh rate and interrupted restoration. Bind the physical serial privately and publish only its alias. Use one new persistent ledger. Charge every phone operation, active wait, retry, transfer and restoration. Bound commands by time remaining. Back up and hash both initial packages before replacement. Refuse setup without a verified restoration path. Never clear data or uninstall. Log original refresh and timeout before any change. Use temporary 60 Hz and 30-minute timeout only as needed. Recheck active display mode, power, battery and thermal state. On every exit stop recording, restore changed packages and settings, then read back both installed hashes and original values. Prioritize recovery after transport loss. Report unverified restoration immediately.

   | Visit | Total active limit | Latest pre-play cutoff | Latest end of collection and transfers |
   |---|---:|---:|---:|
   | Diagnosis | 1,200 s | No play | 1,020 s |
   | Candidate | 2,400 s | 1,500 s | 2,220 s |

   Reserve at least 180 seconds per visit for restoration and 720 seconds in visit two for play. Increase restoration reserve and advance cutoffs if needed. Do not transfer unused time. Budget admission includes remaining captures and overhead. Eight 80-second runs leave 380 seconds in visit one for setup and overhead before restoration. Stop with partial evidence if the remaining work cannot fit.

8. **Qualify each pair on Studio-visible API 34 before its Samsung visit.** Archive build inputs and debug, companion and release APK hashes. Verify build, JVM, lint and release isolation with positive debug and companion checks. Confirm Studio visibility with Dev. Install the exact archived pair and verify both hashes after each change. Run affected course, board, gesture, renderer and evidence tests. Accept only named opt-in skips without IDs. Exercise all four new routes through a full checked lap on the native board, confirm one-copy interior, actual translated wraps, healthy trace joins, count completeness and the legacy seam tests. Check same-position copy counts against the actual draw at phases 0, 0.35 and 1 on both devices before timing. Fail on an extra interior copy. Correct a faulty shared fixture and requalify all placements before retrying. Exercise ordinary accepted and rejected input on the emulator. Repeat after any pair change. Never infer physical speed from emulator timing.

9. **Visit one.** Start the ledger before any Samsung command. Verify SM-A366U, private identity, 60 Hz, starting state, qualified installed pair and route checks before timing. Capture reference only, 80 seconds each in order interior → X → Y → XY, then XY → Y → X → interior. Use chunks of at most seven seconds. Restore and verify before offline analysis. Preserve every attempt. Report the table from Step 6 for both passes. Stop after a valid negative or mixed result. Missing required coverage means partial. Only a supported trigger permits Step 10.

### C. Conditional candidate and real play

10. **Record one prediction before editing.** Save the triggering placement, metric, two pass deltas, affected positions, specific repeated operation, associated time, expected count reduction and predicted display effect. Only remove measured duplicate per-copy preparation without changing any visible operation. For example, if repeated spot transforms account for the excess, compute each once per frame and reuse it across copies. Use a failing focused test for the chosen operation, unchanged reference work, frame changes, resizing, turns and cache invalidation. Implement one guarded `wrap_candidate` debug mode and rerun. Require valid run ID and Classic scope. No candidate in ordinary or release launches. Stop if the measured cause needs a different rendering contract or a second fix.

11. **Prove exactness and savings.** First demonstrate that the new comparison rejects a changed pixel, stale or duplicated draw, wrong mode, blank image, restoration override and missing count. Keep historical assertions unchanged. Compare the actual new mode against reference on the original full seam suite, the two T-017 histories with both orders, 392 distinct draws, 224 comparisons and 16 targets, and the new placements at approach, crossing, body, tail exit and recovery. Include matched interior positions and both-axis overlap, using phases 0, 0.35 and 1 on the new poses. Save board-only PNGs, pose, observed identity, draw IDs, counts and hashes. Require exact same-pose equality, valid controls, zero interventions, reduced targeted work on affected copies and unchanged visible operations. Check the new operation directly. The earlier shading-mask counts apply only to their historical modes. Repeat Step 8 with the new pair and these checks, then repeat the visual and operation checks on Samsung within visit two before timing. Stop and restore on any failure.

12. **Visit two.** Use one fresh qualified pair and the same safety rules. For the selected placement and interior, use reference → candidate → candidate → reference, 80 seconds per run. Alternate placement order within each pair of runs, starting with the selected placement. Protect play time. Confirm Dev is ready immediately before each ordinary launch, reference then candidate, up to 300 capture seconds each. Aim for 32 cells and include both wraps and interior moves. No injected phone input. Ask about pauses and late turns separately. Restore and verify before offline analysis.

13. **Judge and report.** Reapply Steps 5–6. Both candidate wrap runs must strictly beat both fresh wrap references on the triggering metric or metrics, meet whole-run p95 ≤50 ms and p99 ≤83.4 ms, and have zero eligible gaps above 500 ms. When both controls have long gaps require fewer above 100 ms per minute than either. Quiet references cannot demonstrate freeze suppression. Compare each interior candidate with its adjacent interior reference in registered order using the same repeatability thresholds. Report regressions, missing draws, broader freezes and actual operation savings separately.

   Match real turns using [T-017 Step 10](T-017-vivo-shading-and-responsiveness.md#task-1-qualify-and-measure-the-corrected-candidate). Require ≥10 traceable queued turns per mode at length ≥19, pairing equal chronological counts by queue depth and bands 19–24, 25–31 and 32+. Report complete eligible and matched samples, median, p95 and worst recognition-to-acceptance, affected plan and first display, consecutive commit intervals and commit-to-display. Sum acceptance and plan intervals per sample. Keep starts, rejected, unmatched and ambiguous events separate. Include player feedback. Missing evidence, repeatable regression or reported pauses prevent a smooth-play claim.

14. **Close the record.** Recheck checkout, index and archives. Link evidence, actual sessions and model information, decisions, issues, remaining acceptance and handoff from the tracker and dated worklog. Keep the outcome of the investigation separate from whether a fix helped.

### Verification commands

Run from the repository root during Session B. The T-018 host tools below are deliverables. Use fresh IDs and the verified Studio emulator serial. Keep the Samsung binding private. The writer owns all phone commands and verifies the saved decision before visit two.

```powershell
git status --short --branch
git rev-parse HEAD
git merge-base --is-ancestor 87ce82c HEAD
$dir = 'docs/verification/T-018'
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest --console=plain
adb -s $api34 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s $api34 install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s $api34 shell am instrument -w -e class 'com.acp.snakemath.feature.classic.ClassicRendererReplayCourseTest#matchedPlacementsPreserveEveryMove' com.acp.snakemath.test/androidx.test.runner.AndroidJUnitRunner
.\gradlew.bat :app:testDebugUnitTest --tests '*ClassicRendererOptionsTest' --console=plain
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug :app:assembleRelease --console=plain
python -m unittest discover -s $dir -p 'test_*.py'
python "$dir/inspect_release.py" --archive --visit 1
python "$dir/qualify.py" --visit 1 --serial $api34 --run-id $freshId
python "$dir/samsung.py" --visit 1
python "$dir/analyze.py" --visit 1
python "$dir/compare.py" --visit 1
git diff --check
```

Before each focused native run install both freshly assembled APKs on API 34 and verify their hashes. Check runner method and result, including the red failure. The archive command creates a fresh input and APK manifest before inspecting the archived release. For a supported candidate repeat the build and offline suite, then the five host commands with visit 2 and a new ID. Save commands, exit codes, test summaries and artifact identities.

### Review focus

| Risk | Required check |
|---|---|
| A zero-crossing receipt conceals a broken wrap fixture | Steps 2–3 reject one omitted or extra crossing, with the empty list valid only for the matched interior. |
| Tail exit falls outside a trace chunk | Step 5 reconstructs pose from the verified lap ordinal and never joins timing across chunks. |
| A missing count conceals a slow frame | Step 5 preserves the gap and rejects unsupported exclusions. |
| An apparent gain comes from a skipped draw or weaker control | Steps 6 and 11–13 verify exact images, actual counts, fresh controls and both repeats. |
| A retry consumes restoration or play time | Step 7 simulates a failed install, disconnect and cutoff during transfer before any phone access. |

## Definition of done

- [ ] Preservation, focused red/green evidence, all course invariants, trace and ledger rejection cases, build, lint, release checks and Studio API 34 qualification recorded.
- [ ] Eight comparable Samsung reference runs reported with both pass deltas, crossing phases, copy counts, exposure and attribution. Decision and stop reason reproducible.
- [ ] Either the complete comparison justifies stopping, or one supported candidate has full pixel and count evidence, fresh comparisons, matched real turns and player feedback. Missing mandatory samples keep the task partial. A measured negative result is valid.
- [ ] Each used visit stayed inside its cap with verified package and settings restoration. Earlier records preserved. Findings, tracker, issues and worklog linked. No promotion.

### Session B evidence through 2026-12-14

The [exact-pair API 34 qualification](../verification/T-018/receipts/visit-1/qualification.json) passed the four matched routes. The [ordinary launch check](../verification/T-018/receipts/visit-1/ordinary-input.json) captured queued and rejected swipes. The [first Samsung check](../verification/T-018/receipts/samsung-ledger.json) found the registered device unavailable over ADB, so the writer ended before package or setting changes. The [findings](../verification/T-018/findings.md) and [worklog](../worklog/T-018-2026-12-13.md) link the saved red and green evidence.

### Vivo diagnosis continuation on 2026-12-15

Dev directed Session B to use the connected Vivo Y04. [DD-032](../decisions/DD-032-t018-vivo-diagnosis.md) records the device substitution and diagnosis budget. Use `--device vivo` with the physical writer, analyzer and comparator. The archived APKs and the route and evidence gates apply to the Vivo series.

Two [Vivo setups](../verification/T-018/findings.md#vivo-y04-diagnosis-on-2026-12-15) ended at on-device test timeouts. Both starting package hashes and settings were verified after each exit. The diagnosis used 181.375 seconds and stopped before any timing run. The remaining collection budget cannot fit the registered series.

Dev then approved a fresh Vivo diagnosis. Awake-state verification and the full setup window allowed the phase check and all eight captures to finish. [Fresh Vivo findings](../verification/T-018/findings.md#fresh-vivo-diagnosis-on-2026-12-15) document restoration at 913.873 seconds. Only the second-pass interior met coverage, so the comparison remains partial and there is no supported candidate.

## Existing behaviour that must not change

Keep [DD-017](../decisions/DD-017-native-renderer-presentation-contract.md), normal three-cell starts, wraps, scoring, collisions, owner and queue rules, lifecycle, interpolation, layers, both clips, all 28 bands, spots, tail, atlas head and reference default. Preserve existing launch guards, replay courses and archived results.

## Files and lines that matter

Paths below `app/src/<source set>/java/com/acp/snakemath/` use the merged baseline.

- `androidTest/feature/classic/` — extend `ClassicRendererReplayCourse.kt:8–43`, `ClassicRendererReplayCourseTest.kt:11–end` and `ClassicRendererTraceTest.kt:37–196` for placements and receipts. Extend `ClassicRendererExperimentTest.kt:54–100,159–374,446–510` and `ShadingParityEvidence.kt:89–end` for the conditional mode. Test with `ShadingParityEvidenceTest.kt`. Reuse `androidTest/core/ui/drawing/GameBoardTest.kt` and `androidTest/feature/classic/ClassicGestureTest.kt`.
- `main/core/ui/drawing/` — `GameBoard.kt:80–114` records work around copies. `SnakeDrawing.kt:41–154` owns per-frame preparation and drawing. `ClassicRendererOptions.kt:3–17` holds options. Leave `RenderHistory.kt`, `SnakeGeometry.kt` and engine rules intact.
- `debug/core/ui/drawing/` — `ClassicTrace.kt:73–end`, `ClassicRendererExperiment.kt:23–43`, `ShadingParityProbe.kt:29–end`. Mirror trace no-ops in `release/core/ui/drawing/ClassicTrace.kt`. Test in `testDebug/core/ui/drawing/ClassicRendererOptionsTest.kt`, `ClassicTraceFactsTest.kt` and conditional `WrapCandidateTest.kt`. Keep candidate implementation in `debug/core/ui/drawing/WrapCandidate.kt` with a release no-op counterpart only if required by shared drawing.
- Create `docs/verification/T-018/` with `.gitignore`, `README.md`, `inspect_release.py`, `qualify.py`, `samsung.py`, `capture.py`, `frames.sql`, `events.sql`, `analyze.py`, `compare.py`, `verify_run.py`, `test_samsung.py`, `test_analysis.py`, `test_comparison.py`, `test_parity.py`, `attempts.json`, `findings.md` and `receipts/` for baseline, ledger, per-visit identities, qualification, decision and per-run evidence. Ignore `local/` for archives, device bindings and raw captures. Adapt [T-017](../verification/T-017/README.md) in the new directory. Reuse T-012 health SQL and derive queries from T-015 with enclosing draw bounds and operation counts. Keep earlier tools read-only.
- Update this task, [tracker](../task-tracker.md), [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md) and a new dated worklog under `docs/worklog/`. Link [ISS-020](../issues/ISS-020-vivo-interior-fixture-copy-count.md), [ISS-022](../issues/ISS-022-vivo-trace-slice-depth.md) and [ISS-023](../issues/ISS-023-vivo-visible-shading-pixel-parity.md). Use project templates for new records.

## Reference

The reference is the same-device board at each identical pose. Preserve the [T-017 target and histories](../verification/T-017/findings.md#exact-board-comparison). No screen redesign.

## Out of scope

Vivo or other phone testing, second remedies, changed visual tolerances, slower gameplay, input changes, new rendering backends, MDAS, persistence, enabling a candidate by default, commits and publishing.
