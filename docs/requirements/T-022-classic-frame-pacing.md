# T-022 Test Classic frame pacing under two animated loads

**Owner:** Dev with Codex · **Created:** 2026-12-19 · **Source:** [P-022](P-022-classic-frame-pacing.md) agreed by Dev on 2026-12-19 and [DD-036](../decisions/DD-036-classic-animated-board-performance.md).

**Status:** T-022 approved on 2026-12-19 by Dev for a new Session B. Dev answered “yes” to the separate task approval request following the recommendation of Astra High with subagents and staged reviews.

**Complexity and routing** — Complex. Build isolation, clip bounds, animation timing and evidence coverage can each invalidate the comparison. Use Astra High for subagent-driven implementation with staged reviews and one whole-diff review. One controller owns all device work and the attempt ledger. Reviewers use saved evidence only.

**Session B handoff** — Start with the [entry checks](#session-b-entry-and-review-focus) and the failing host test for clipped excess time. Follow the [verification commands](#verification-commands) as each stage becomes ready. Use only the two qualification and twenty timed attempts in DD-036. Return the implementation and test report to the original Session A for independent review, tests and the worklog.

**Planning record** — Session A used local Superpowers 7.1.0 brainstorming and writing-plans under `C:/Users/ThinkPad/.codex/plugins/cache/openai-curated-remote/superpowers/7.1.0/skills/`. See [P-022](P-022-classic-frame-pacing.md#8-risks-and-what-i-do-not-know-yet) for runtime and builder checks. Context7 returned current Android documentation for the build selection because AGP 9.4.0 was not indexed. Verify the actual build locally.

## Requirement

Measure whether Classic can meet [P-022's targets](P-022-classic-frame-pacing.md#7-how-we-will-know-it-works) on the same two-axis replay with today's board and both animated loads. Deliver a reproducible comparison that identifies the benefit of skipping invisible work, the cost of the extra objects and any impact on steering.

## Steps

### Session B entry and review focus

- [ ] Confirm task approval, actual model and effort, and local executing-plans, subagent-driven-development, test-driven-development, systematic-debugging and verification-before-completion resources. Read [AGENTS](../../AGENTS.md#session-protocol), the [PRD](../snake-math-prd.md#development-approach), [handoff](../android-prototype-handoff.md), [architecture](../architecture.md), [design guide](../design-system/README.md) and [tokens](../design-system/tokens.json). Inspect status, untracked files, build settings and existing T-021 changes. Record the starting revision and input hashes, preserve unrelated edits and mark T-022 In progress in the [tracker](../task-tracker.md).
- [ ] Follow each numbered step in order. Save the failing assertion before each fix and rerun the focused checks afterward. Resolve review findings before the next stage. Never spend a trace to debug a host calculation.

| Review focus | Expected behavior | Stage |
|---|---|---|
| The measurement starts or ends during a freeze | Only excess inside the window counts. Unknown boundaries invalidate coverage. | 1 |
| Trace loss resembles a missed move | Distinguish a known missed presentation from absent evidence. | 1, 4 |
| The wrong build or renderer runs | Reject fallback, mixed identities and stale receipts before comparison. | 2, 4 |
| A fractional turn barely intersects a wrap edge | Preserve every visible pixel including antialiasing, tongue and shadow. | 3 |
| Decorations advance while the snake freezes or pauses | Count snake motion independently. Freeze visual time on pause. | 3, 4 |

### 1. Prove scoring on the host

Use `docs/verification/T-022/` for all new host files. Add `.gitignore` for `/local/` and Python bytecode before producing private evidence. Use the [host commands](#verification-commands) for every red and green run.

- [ ] In `test_pacing.py`, write these failing boundary tests, using integer nanoseconds and a synthetic 10 ms refresh. Include unordered and duplicate timestamps, absent bracketing presentations and a repeated snake pose with moving decorations.

```python
def test_clipped_excess(self):
    self.assertEqual(excess_ns([0, 50_000_000, 100_000_000], 30_000_000, 80_000_000, 10_000_000), 29_900_000)
    self.assertEqual(excess_ns([0, 20_100_000], 0, 20_100_000, 10_000_000), 0)
    with self.assertRaises(ValueError):
        excess_ns([1, 30_000_000], 0, 30_000_000, 10_000_000)
```

- [ ] Implement `pacing.py` with `excess_ns(stamps: list[int], start: int, end: int, refresh: int) -> int`. Validate chronological coverage and positive durations. Sum `max(0, min(b, end) - max(start, a + 2 * refresh + 100_000))` over adjacent actual presentations. Confirm the tests pass.
- [ ] Test `meets_ratio(baseline: tuple[int, int], candidates: dict[str, tuple[int, int]]) -> bool | None` in the same files. Each tuple holds excess and active nanoseconds. For equal durations and exactly 1,000,000,000 ns baseline excess, assert 10,000,000 ns each passes and E at 10,000,001 fails. Assert 999,999,999 ns baseline yields `None`. Test unequal durations, zero observed excess, missing E and duplicate runs. Require exactly C, D and E. B never sets the denominator.
- [ ] Implement the comparison with integer cross-products for each profile and repeat. Keep absolute targets separate. Test a complete negative series, a failed heavier load, an unobserved move with complete frame evidence, and unknown evidence from packet loss. A missing presentation proven by continuous evidence fails motion and stays in the results. Incomplete evidence leaves the comparison partial. Reject zero or negative exposure. Report any zero excess alongside the measured duration. Run the suite green.

### 2. Isolate the benchmark and prove the replay transport

- [ ] Write `test_capture.py` failures for a debuggable target, wrong package, missing profileable flag, mismatched app/test signatures, a missing mesh marker and any experiment marker in release. Test receipt chunks in the wrong order, missing, duplicated, stale or corrupt. Run the host suite red.
- [ ] In `app/build.gradle.kts` add a release-derived, locally signed, non-debuggable `pacing` build with application ID suffix `.pacing`. Limit shell profiling to `app/src/pacing/AndroidManifest.xml`. Select the [test build type](https://developer.android.com/studio/test/advanced-test-setup) only with `-PsmPacing=true`. Keep normal debug testing intact. Share the debug drawing source directory only, excluding the inspection UI, resources and launchers. Move the inspection-only test to `androidTestDebug` so it still runs on debug. Verify both test APKs assemble.
- [ ] In `capture.py` implement `--verify-build` using the actual merged manifests, APK signing identities and DEX contents. Record hashes for pacing, its companion, debug, its companion and release. Add trace configurations, SQL and the pinned processor to the final preflight in stage 4. Require no new selector, sprite, replay or trace strings in release. Check both installation identities before each attempt. Do not alter T-020/T-021 selection rules.
- [ ] In `PacingReplayTest.kt` add `rejectsInvalidSceneOrRun` for unknown scenes, bad profile, reused ID and malformed IDs outside `T022-[0-9a-f]{16}`. Run red, then implement `replay()` using the [existing course](../../app/src/androidTest/java/com/acp/snakemath/feature/classic/ClassicRendererReplayCourse.kt), real GameViewModel, input sequence, clock anchors and checked move history from `ClassicMeshReplayTest.kt`. Emit run, session, scene, profile and boundary identities, accepted turns, plans, commits and closing evidence. For timed runs start with head 31, warm to 127, measure heads 127–318 and close at 319. Keep recording until the next presentation needed to bracket the end. Use a separate short qualification mode and an untimed smoke mode. Neither may qualify as a timed run.
- [ ] Return the fixture after the measured window through [instrumentation status](https://developer.android.com/reference/android/app/Instrumentation#sendStatus(int,%20android.os.Bundle)) in ordered, bounded chunks with run ID, count and digest. Reassemble and validate it in `capture.py` before accepting the result. Avoid the old debug-only private file retrieval. Implement `--smoke` and confirm host tests, assembly and an untimed reference fixture round trip on both profiles. Repeat build verification after the final changes.

### 3. Reduce invisible work and render both loads

- [ ] In `PacingBoardTest.kt` write `boundedCopiesMatchMesh` and `skipsInvisibleSubmissions`. Render identical B/C hardware frames at native scale and compare every pixel. Include interior, X, Y, XY, fractional turns, grazing edges, tongue entry, tail exit, growth, restart and the four-copy head-50 pose. Assert strict reduction in recorded component draws on the four-copy fixture and no increase across the matrix. Run red before enabling C.
- [ ] In the drawing files below, route A to reference and B to the original mesh. C/D/E use the same mesh with conservative per-translation bounds. Keep one pacing-only scene selector and an inert default in other variants. Match `body` by passing `(canvas: Canvas, translation: RoutePoint, board: BoardSize, cellPx: Double)` to `ClassicMeshLayer.shadow` and `head` and their implementation. Cache component bounds when preparing geometry. Include outline, antialiasing and filtering margins, shadow offset, rotated spots and the whole head atlas. Draw whenever uncertain. Count actual submissions separately from preparation. Keep order, precision and existing B triangle ranges. Confirm the tests pass. Stop before timed attempts on any B/C pixel change or no demonstrated work reduction.
- [ ] In `PacingSceneTest.kt` assert `loadCountsAndPlacement`, `heavyExtendsLight` and `pauseFreezesVisualTime`. Assert distinct cell counts 14 and 28, moving counts 6 and 12, D identical to the first 14 objects of E and no intersection with the full wrapped route or apple. Test all animation extrema and restart. In `PacingBoardTest.kt` assert actual visible differences at known phases, fixed counts during four-copy wraps, unchanged snake pixels and a stationary snake while extras move. Run red.
- [ ] Implement `PacingScene.kt` with `fun objectsFor(scene: Char, board: BoardSize): List<PacingObject>` and `PacingSprites.kt` in the isolated variant. Use a deterministic ordered list of free cells with one-cell clearance from the replay route and apple. Freeze the list and animation parameters in the fixture receipt. D has eight static tufts, four swaying tufts and two jumping crickets. E adds the same mix. Keep each test sprite including shadow inside its cell, use transparent edges and distinct phase offsets. Prepare images once per size, reuse static drawing, and sample a shared active visual clock for all motion. Pause excludes elapsed background time. Draw once behind gameplay inside the board clip, outside the translated snake loop. No per-object jobs or per-frame decoding. A/B/C have no extras. Use identical clock and invalidation policies for D and E.
- [ ] Record requested and effective scene, counts, animation phase and work alongside existing per-frame identity and snake pose. Use equivalent marker overhead across scenes. Run the focused suite green, the full debug checks and ordinary three-cell play on each profile. Check real swipes, queued turns, wrap, growth, background pause, explicit resume, retry and normal-speed appearance. Save matched stills and review A/B differences under [DD-034](../decisions/DD-034-classic-canvas-mesh.md). Keep any exact [ISS-024](../issues/ISS-024-tablet-visible-shading-pixel-parity.md) failure visible and investigate all deviations.

### 4. Protect attempts and measure the five scenes

- [ ] Add failures in `test_capture.py` and `test_report.py` for concurrent reservations, interruption, reordered or reused slots, timeouts during cleanup, mixed APKs, missing scene markers, wrong course, fallback, dropped frames, ambiguous tokens, repeated poses, lost packets and failed report replacement. Confirm red. Reuse [T-021's offline evidence](T-021-classic-wrap-timing.md#reproduce-offline) as historical controls only. Require rejection of the excluded phone repeat.
- [ ] Add `trace.pbtxt`, `qualify.pbtxt`, `events.sql`, `frames.sql` and `report.py`. Extend `capture.py` with `--preflight`, `--qualify`, `--series` and `--report`. Adapt the T-020 configuration and T-021 queries to the pacing package and markers. Bind fixture, trace, installed build and frame identities. Include adjacent presentations, startup and closing anchors, trace health and actual displayed timestamps. Audit repeated snake poses separately from animation. Preserve the old evidence. Verify historical data parsing, synthetic A–E cases and clean failure handling offline before recording.
- [ ] Use one durable, exclusively locked `local/attempts.json`. Reserve a unique ID before starting each recorder. Count interrupted, failed and expired attempts once. Limit qualification recording to 15 seconds per profile, one each. Prove linkage, marker access and receipt retrieval on both before any timed run. On failed qualification stop and report the blocker. No silent replacement, debugging trace or extra Session A capture.
- [ ] After both qualifications pass, run Pixel 6 Pro API 34 at 1440 × 3120, then Pixel Tablet API 36 at 2560 × 1600, Studio-visible at nominal 60 Hz. Check identity, native size, actual refresh, graphics backend, host conditions and disk space. Each profile has A/B/C/D/E then E/D/C/B/A. Use the same APK pair and course, one 96-move warm-up and two measured laps per attempt. Enforce 240 seconds including cleanup with a monotonic deadline. Twenty timed attempts total. Retain failure evidence. Stop on unsafe cleanup, changed conditions or invalid prerequisites.
- [ ] Run `--report` offline. Publish sanitized `receipts/summary.json`, `receipts/moves.csv` and `findings.md` with hashes, coverage, failures, counts, active seconds, excess rates, p50/p95/worst timing, steering delay, board drawing p95 and deadline margin when observable. Show A→C, B→C, C→D, C→E, A→D and A→E per repeat and profile. Avoid pooling. Include qualification outcomes separately. Verify consistent replacement on write errors under [ISS-026](../issues/ISS-026-timing-report-replacement.md). Run host suites green and reproduce the report byte for byte from saved inputs.

### Verification commands

Run from the repository root in PowerShell. T-022 scripts and Gradle tasks below are planned deliverables. Run each command when its stage is ready. Repeat focused tests before and after changes. Run device commands only on the selected Studio-visible emulator. Use `--smoke` for untimed receipt retrieval without starting a recorder. Run connected checks separately on each profile and retain their outputs before switching. Run both qualifications before either timed series. Each `--series` invocation processes only remaining slots for that profile in ledger order.

```powershell
$dir = 'docs/verification/T-022'
python -m unittest discover -s $dir -p 'test_*.py'
python -m unittest discover -s docs/verification/T-021 -p 'test_*.py'
python -m unittest discover -s docs/verification/T-020 -p 'test_*.py'
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug :app:assembleRelease --console=plain
.\gradlew.bat -PsmPacing=true :app:assemblePacing :app:assemblePacingAndroidTest :app:testPacingUnitTest :app:lintPacing --console=plain
python "$dir/capture.py" --preflight
python "$dir/capture.py" --verify-build
.\gradlew.bat :app:connectedDebugAndroidTest --console=plain
.\gradlew.bat -PsmPacing=true :app:connectedPacingAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.acp.snakemath.core.ui.drawing.PacingBoardTest,com.acp.snakemath.feature.classic.PacingReplayTest" --console=plain
python "$dir/capture.py" --smoke --profile phone --studio-visible
python "$dir/capture.py" --smoke --profile tablet --studio-visible
python "$dir/capture.py" --qualify --profile phone --studio-visible
python "$dir/capture.py" --qualify --profile tablet --studio-visible
python "$dir/capture.py" --series --profile phone --studio-visible
python "$dir/capture.py" --series --profile tablet --studio-visible
python "$dir/capture.py" --report
```

The host runner installs and checks the pacing pair before smoke and each recording series. Focused connected tests must skip the opt-in replay without explicit arguments. Expect passing builds, unit tests, host tests, isolation checks and no new lint or connected failures. Record actual counts, assumptions and any inherited failure.

### 5. Return to Session A

- [ ] Session B completes the selected reviews, fixes findings, reruns affected tests and adds a **Session B report** here under Steps. Link evidence, revisions, untracked files, models, dates, corrections, limits and exact commands. Preserve the submitted report and its hashes in ignored local storage. Update the tracker to In progress awaiting Session A review and tests, or Blocked with the dependency. Send the original Session A the handoff. Leave acceptance and worklog open.
- [ ] Session A independently reviews tracked and untracked changes, checks receipts and ledger, reruns the three host suites, build and isolation checks and offline report against preserved bytes. Independently recompute rate and motion verdicts from saved observations. Return findings to B and recheck fixes. Only then write the worklog from the [template](../worklog/TEMPLATE-worklog.md), update [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md), tracker and acceptance. No commits without authorization.

## Definition of done

- [ ] One isolated non-debuggable build and verified companion support A–E. Release and debug defaults remain intact. B/C native pixels match and measured submission counts fall.
- [ ] Both loads preserve the replay and game state. Visible animation, pause, gameplay smoke tests, reviews and independent checks have recorded outcomes.
- [ ] Both qualifications and all twenty timed runs have complete evidence for 3,840 measured transitions, including any proven missed presentations. Report incomplete evidence or an early stop as partial.
- [ ] Every repeat has a separate observed 100× verdict and absolute performance verdict. A complete negative result finishes the experiment. Only a pass on both measures across both profiles supports the candidate.
- [ ] For C, D and E separately, report whether at least 95% of intervals fit one refresh, 99% fit two, no display or changed-snake-pose gap exceeds 100 ms, tick p95 is within one refresh of 240 ms, every plan shows motion within two refreshes and accepted turns reach the intended plans. Use 0.1 ms tolerance only at refresh boundaries. No dropped turns or catch-up bursts.
- [ ] Session A has independently reviewed, tested and recorded the result with explicit limits.

## Existing behaviour that must not change

- Preserve reference default and fallbacks, mesh opt-in, shading, atlas head, native resolution and [DD-017](../decisions/DD-017-native-renderer-presentation-contract.md). Keep the two-turn queue, 240 ms loop, scoring, apple placement, self-collision, growth, pause and restart unchanged.
- Preserve T-020/T-021 commands, evidence and spent budgets. [ISS-025](../issues/ISS-025-classic-phone-trace-packet-loss.md) stays excluded. Do not change production gameplay for a test scene.

## Files and lines that matter

Paths below use `app/src/<sourceSet>/java/com/acp/snakemath/` as the Kotlin root. Use the named symbols as anchors.

| Path | Responsibility |
|---|---|
| `app/build.gradle.kts`, `app/src/pacing/AndroidManifest.xml` | Build type, instrumentation selection, local signing and profiling. |
| `androidTest/debug/renderer/RendererInspectionTest.kt` → `androidTestDebug/debug/renderer/RendererInspectionTest.kt` | Keep the inspection activity test debug-only. |
| `main/core/ui/drawing/{GameBoard,ClassicMeshLayer,SnakeArt}.kt` | Draw hook, translated clip inputs and prepared art bounds. Keep release hooks inert. |
| `debug/core/ui/drawing/{ClassicRendererExperiment,ClassicMeshDrawing,ClassicMeshWork}.kt` | Shared selector integration, visibility decisions and counters. Use variant-specific hooks outside this shared directory. |
| `{debug,pacing,release}/core/ui/variant/BoardVariant.kt` | Scene selection, drawing and tracing in pacing. Compile away inert paths elsewhere. This path lies outside the shared drawing directory. |
| `pacing/core/ui/drawing/{PacingScene,PacingSprites}.kt`, `testPacing/core/ui/drawing/PacingSceneTest.kt` | Isolated deterministic workload, placement and tests. |
| `androidTestPacing/core/ui/drawing/PacingBoardTest.kt`, `androidTestPacing/feature/classic/PacingReplayTest.kt` | Native visual, work and replay checks. Read existing `ClassicMeshBoardTest.kt`, `ClassicMeshReplayTest.kt` and `ClassicRendererReplayCourse.kt`. |
| `docs/verification/T-022/` | Files named in stages 1 and 4 plus sanitized build, isolation, tests, qualification and visual receipts under `receipts/`. Ignore raw traces, identifiers and unsanitized logs under `local/`. Follow [publication rules](../trace/README.md#public-verification-records). |

## Reference

The [T-020 phone mesh still](../verification/T-020/receipts/phone-visual/head50-mesh.png) anchors the four-copy pose. Keep head, tongue, shadows, spot positions, seams and apple intact. Compare live matched B/C frames for exact pixel parity. The still supplies no timing evidence. [P-022](P-022-classic-frame-pacing.md) · [DD-036](../decisions/DD-036-classic-animated-board-performance.md) · [T-021 findings](../verification/T-021/findings.md)

## Out of scope

- Physical devices, default or release promotion, production artwork, collectibles, bonus rules, additional optimizations, altered gameplay timing, renderer replacement, M4.6 and MDAS. No extra traces or retrospective reclassification of prior work.
