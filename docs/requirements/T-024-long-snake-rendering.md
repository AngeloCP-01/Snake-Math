# T-024 Keep Classic responsive with a long snake

**Owner:** Dev with Claude · **Created:** 2026-12-23 · **Source:** [P-024](P-024-long-snake-rendering.md) · [DD-039](../decisions/DD-039-mesh-default-in-test-builds.md)

**Approval:** On 2026-12-23 Dev authorized the proposal, this task and subagent implementation together, before reading either document. Implementation subagents take the place of a separate Session B for this task. Session A keeps the independent review, tests and worklog.

**Scope addition:** Dev asked on 2026-12-23, after approval, to include wrapping around the edges because lag usually appears there.

**Status:** Partial. Delivered on 2026-12-23 with the move target missed. [Worklog](../worklog/T-024-2026-12-23.md)

**Complexity:** Complex. It changes the renderer used in ordinary play and depends on noisy timing evidence.

**Execution profile:** Subagent-driven, using the locally installed Superpowers 7.1.0. Implementers use Sonnet at high effort. The whole-diff reviewer uses Opus at high effort. Record the actual models in the worklog.

**Goal:** Classic stays responsive on the phone emulator up to 96 cells in the debug and pacing builds.

**Spec:** [P-024](P-024-long-snake-rendering.md), especially section 7.

## Requirement

On the Pixel 6 Pro API 34 emulator, ordinary Classic in the debug and pacing builds must stay responsive as the snake grows, without changing its look or rules.

## Global Constraints

- Do not commit, stage, push, stash or switch branches. Work on `feature/t024-long-snake-rendering`. Leave `skills-lock.json` alone.
- Kotlin only. No new dependencies. Follow the existing drawing and test style.
- Preserve the 240 ms cadence, two-turn queue, scoring, growth, crickets, grass, pause and resume, and the snake's colors and shape.
- Release behavior stays unchanged. Do not edit `app/src/release`.
- Do not use the T-020, T-021 or T-022 recorders, replay tests or ledgers, and do not edit their evidence.
- Use only `emulator-5554`. Never restart it, wipe it or start another device. One agent uses it at a time. Stop only processes you started.
- Timing runs go one at a time. Keep each run near one minute. Run independent builds and offline checks in one Gradle command.
- Record exact failures. [ISS-024](../issues/ISS-024-tablet-visible-shading-pixel-parity.md) is a known tablet-only failure and must not be hidden or fixed here.

## Review Focus

- A software canvas or API 28 device must still draw the snake with the current renderer.
- Crickets and grass must stay on for ordinary launches and off for explicit experiment launches.
- Pause, resume and restart must keep the same renderer and must not leave stale snake artwork.
- Wrapping across a corner must draw every visible copy of the body and head.
- A 3-cell snake has an empty cached middle section and must still draw correctly.

## Steps

### Task 1: Compare both renderers by snake length

**Files:**
- Create: `app/src/androidTest/java/com/acp/snakemath/feature/classic/ClassicLengthPlaybackTest.kt`
- Create: `docs/verification/T-024/measure.sh`, `docs/verification/T-024/summarize.sh`, `docs/verification/T-024/README.md`
- Create: `docs/verification/T-024/receipts/baseline.csv`

**Interfaces:**
- Consumes: `classicCycle`, `directionBetween`, `GameViewModel`, `ClassicGameRoute`, `WithClassicRendererExperiment`, `RENDERER_MODE_EXTRA`, `RENDERER_RUN_EXTRA`.
- Produces: the opt-in test `ClassicLengthPlaybackTest.playAtFixedLength` with instrumentation arguments `smLengthCells` (integer), `smLengthMode` (`reference`, `mesh_bounded`, `canvas_mesh` or `default`), `smLengthCourse` (`interior` or `wrap`) and `smLengthSeconds` (default 35). `measure.sh <debug|pacing> <mode> <course> <cells> <repeat>` appends one row to a CSV.

- [x] Write the fixture. Skip it unless `smLengthCells` is present. Reuse the safe-cycle steering from `ClassicPlaybackMeasurementTest` with `Random(9)` for apples. Construct the owner with `enableCrickets = true`, a fixed grass seed of 9 and a cricket roll of 99, so grass is drawn and no cricket appears. For the two explicit modes, wrap the content with that mode and run ID `T024-length`. For `default`, wrap it with an empty `Intent`, which is what an ordinary launch supplies.
- [x] Support two courses. `interior` is the safe cycle, which never crosses an edge. `wrap` moves right 11 cells and down one, over and over, so the head crosses the side edges on every row and the top and bottom edges every 16 rows. Start it with the body already laid along that path. Check in the fixture that every step is a legal neighbor, that the body never overlaps itself, and that at least one horizontal and one vertical crossing happened during the sample. Log the crossing counts.
- [x] `mesh_bounded` is the candidate: the mesh with off-board copies skipped. The pacing build already offers it as scene C, selected by `smPacingScene=C`, mode `canvas_mesh` and a run ID matching `T022-[0-9a-f]{16}`. This uses only that launch switch, not the T-022 recorder or ledger. Assert that the bounded mesh is really active.
- [x] Log one line with tag `SM.length` when play starts and one JSON line when it ends: `cells`, `finalCells`, `mode`, `course`, `elapsedMs`, `moves`, `wrapsX`, `wrapsY`. Logcat works in both builds. Assert that the round is still running at the end and that `finalCells` is at least `cells`.
- [x] Write `measure.sh`. Wait for the start line, let play settle for 3 seconds, enable `SurfaceFlinger --timestats`, sample 25 seconds, dump, disable, and wait for the fixture result. Fail with a clear message if the fixture fails or the sampled layer is missing. Use whole seconds in device shell arithmetic, because its integers are 32-bit.
- [x] Write `summarize.sh` to read the app layer's `presentToPresent` histogram. CSV columns: `build,mode,course,cells,repeat,fps,gaps,over100,over250,longest_ms,moves,expected_moves,result`. Compute fps as `gaps / sampled seconds`. Compute `expected_moves` as `elapsedMs / 240`. `result` applies P-024 section 7 item 1. Prove the parser with a small saved histogram and known totals before using it.
- [x] Assemble the pacing pair and install it: `./gradlew.bat -PsmPacing=true :app:assemblePacing :app:assemblePacingAndroidTest --console=plain`.
- [x] Measure the pacing build at 32, 64 and 96 cells on both courses, `reference` and `mesh_bounded`, two repeats (24 runs). Use `reference` then `mesh_bounded` for repeat 1 and the opposite order for repeat 2. Note the top PC processes at the time. Keep failed attempts in the CSV with the reason.
- [x] Report whether `mesh_bounded` meets the targets on each course, and how much wrapping adds for each renderer. Do not change production code in this task.

### Task 2: Correct the mesh if Task 1 misses the targets

Skip this task if every `mesh_bounded` row passes.

**Files:**
- Modify: `app/src/debug/java/com/acp/snakemath/core/ui/drawing/ClassicMeshDrawing.kt`
- Modify if needed: `ClassicMeshBuffer.kt`, `ClassicMeshRoute.kt` in the same folder
- Test: `app/src/testDebug/java/com/acp/snakemath/core/ui/drawing/`, `app/src/androidTest/java/com/acp/snakemath/core/ui/drawing/ClassicMeshBoardTest.kt`

**Interfaces:**
- Consumes: Task 1's fixture and scripts.
- Produces: the same `ClassicMeshLayer` interface, unchanged.

- [x] Find the main cost at 96 cells, on the course that performs worst, before changing anything. Use `dumpsys gfxinfo <package> framestats` to separate UI-thread drawing from render-thread work. Write down the numbers and which one dominates.
- [x] Make one focused correction to that cost. Task 1 found the leading candidate: every translated copy submits the full-length outline for the shadow, base and clip, and a long wrapping snake has up to 18 copies. Split the body along its length into short pieces with known bounds. For each copy, submit only an outline built from the pieces that can appear on the board. Keep one combined path per copy, so the translucent shadow does not darken where pieces overlap. Reuse a copy's unchanging middle pieces for the whole interval instead of rebuilding them each frame. Give the piece culling its own switch, used by ordinary play only, so the T-020 and T-022 modes keep their exact output.
- [x] Write a failing test first for the property the correction relies on, then make it pass.
- [x] Run `ClassicMeshBoardTest` on the emulator. Its limit on large pixel differences must not be loosened. Add a 96-cell pose with the same limit.
- [x] Prove that culling loses nothing: on 32-cell and 96-cell wrapping poses, with top and bottom crossings included, compare the board with culling on and off at several phases. Pixels must match, or stay within the existing large-difference limit with the count reported.
- [x] Add `docs/verification/T-024/.gitattributes` that keeps the scripts and parser fixtures at LF line endings.
- [x] Rerun the twelve `mesh_bounded` pacing measurements, plus two 3-cell interior runs for reference into `receipts/corrected.csv`. Report the result, even if it still misses. Do not stack a second optimization.

### Task 3: Use the mesh for ordinary Classic in the test builds

Start only when the controller confirms the DD-039 condition.

**Files:**
- Modify: `app/src/debug/java/com/acp/snakemath/core/ui/drawing/ClassicRendererExperiment.kt`
- Test: `app/src/testDebug/java/com/acp/snakemath/core/ui/drawing/ClassicRendererOptionsTest.kt`, `app/src/androidTest/java/com/acp/snakemath/feature/classic/ClassicRendererExperimentTest.kt`, `app/src/androidTest/java/com/acp/snakemath/feature/classic/ClassicCricketScreenTest.kt`

**Interfaces:**
- Produces: `internal fun ordinaryRendererSession(sdk: Int): ClassicRendererSession`. It returns mode `canvas_mesh` with a null `runId` for `sdk >= 29`, and `ClassicRendererSession()` below that. `rendererLaunchSelection` returns it whenever the run ID is missing or invalid.

- [x] Write failing JVM tests: API 28 gives `reference`, API 29 gives `canvas_mesh`, both with a null run ID. An explicit `reference` launch with a valid run ID stays `reference`.
- [x] Implement the selection. `createClassicMesh` must accept a session with a null run ID. Turn on `boundedCopies` and the Task 2 piece culling for ordinary sessions only, so the T-020 and T-022 modes keep their behavior. Leave the composition-local default as the current renderer, so content without the launch wrapper is unchanged.
- [x] Update the native tests that expect `run=- mode=reference` from an ordinary launch on API 29 or newer. Do not weaken any other assertion.
- [x] Add native checks: an ordinary launch uses the mesh with a non-null grass seed, keeps it after background, resume and restart, and draws a wrapped corner and a 3-cell snake.
- [x] Measure the `default` mode twice at 32, 64 and 96 cells on each course on the pacing build, with `reference` at 96 cells interleaved on both courses. Then measure ordinary three-cell play twice each for `default` and `reference` with the fixture at `smLengthCells=3`. Save to `receipts/default.csv`.
- [x] Run the full verification commands below. Save matched stills at 3 and 96 cells for both renderers under `docs/verification/T-024/stills/`.

### Verification commands

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:assembleRelease :app:testDebugUnitTest :app:lintDebug --console=plain
.\gradlew.bat -PsmPacing=true :app:assemblePacing :app:assemblePacingAndroidTest :app:testPacingUnitTest :app:lintPacing --console=plain
.\gradlew.bat :app:connectedDebugAndroidTest --console=plain
.\gradlew.bat -PsmPacing=true :app:connectedPacingAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.acp.snakemath.core.ui.drawing.PacingBoardTest" --console=plain
```

### Session B report

**Tasks 1 to 3 finished on 2026-12-23 by subagents.** Outcome: partial, because the move target is missed.

- **Task 1.** Fixture, scripts and [baseline](../verification/T-024/receipts/baseline.csv). The mesh was faster at every length. Wrapping at 96 cells still missed the frame-rate target at 25 fps.
- **Task 2.** Each wrapped copy submits only its visible body. The reviewer first rejected the pixel test because it could miss a lost shadow. The stronger test fails when the shadow, the tail or the culling is removed on purpose. [Corrected rows](../verification/T-024/receipts/corrected.csv)
- **Task 3.** Ordinary play in debug and pacing uses the mesh from API 29. [Final rows](../verification/T-024/receipts/default.csv)
- **Checks.** Debug unit tests 159 of 159, pacing 124 of 124, lint without errors, all builds passed, `PacingBoardTest` 4 of 4. Phone suite: 125 cases, 9 opt-in skips and one failure, [ISS-029](../issues/ISS-029-long-snake-mesh-edge-blending.md).
- **Whole-change review.** No code defect. It asked for debug-build timing, which Session A added.

Session A's independent results are in the [worklog](../worklog/T-024-2026-12-23.md).

## Definition of done

- [x] `baseline.csv` has two repeats of both renderers at 32, 64 and 96 cells, inside the board and wrapping, on the pacing build.
- [x] The renderer used in ordinary play meets every target in P-024 section 7 items 1 to 3, or the task is recorded as partial with the exact misses.
- [x] Ordinary Classic in debug and pacing uses the mesh on API 29 and newer, with crickets and grass on. Release and fallback behavior is unchanged.
- [ ] Builds, JVM tests and lint pass. The phone connected suite passes apart from documented opt-in skips. Open: ISS-029 fails, awaiting Dev's visual decision.
- [x] Matched stills are ready for Dev's visual approval. That approval stays open until Dev gives it.
- [x] Session A has reviewed the diff, rerun checks and written the worklog.

## Existing behaviour that must not change

- Game rules, movement cadence, input, pause and restart from [DD-019](../decisions/DD-019-classic-session-lifecycle-and-back.md), and cricket and grass behavior from [DD-037](../decisions/DD-037-classic-cricket-rewards.md) and [DD-038](../decisions/DD-038-classic-ambient-board.md).
- The approved snake look in [DD-017](../decisions/DD-017-native-renderer-presentation-contract.md).
- Explicit experiment launches and the T-020 to T-022 fixtures.

## Files and lines that matter

- `app/src/debug/java/com/acp/snakemath/core/ui/drawing/ClassicMeshDrawing.kt:48` — `prepare` rebuilds the outline each frame.
- `app/src/debug/java/com/acp/snakemath/core/ui/drawing/ClassicRendererExperiment.kt:52` — launch selection.
- `app/src/main/java/com/acp/snakemath/core/ui/drawing/GameBoard.kt:70` — picks and draws the renderer.
- `app/src/main/java/com/acp/snakemath/app/navigation/SnakeMathNavHost.kt:95` — a null run ID turns crickets on.
- `app/src/androidTest/java/com/acp/snakemath/feature/classic/ClassicPlaybackMeasurementTest.kt` — safe steering to reuse.

## Reference

[T-020 mesh still](../verification/T-020/receipts/phone-visual/head50-mesh.png). The body, spots, head, tongue, shadow and wrapped edges must look the same as in the current renderer.

## Out of scope

- Release default, physical phones, tablet timing, MDAS, M4.6, the DD-036 100× goal, new artwork and further optimizations.
