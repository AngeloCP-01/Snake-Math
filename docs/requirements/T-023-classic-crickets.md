# T-023 Add collectible crickets and ambient grass to Classic

**Owner:** Dev with Codex · **Created:** 2026-12-21 · **Source:** [P-023](P-023-ambient-board-decorations.md) agreed by Dev on 2026-12-21, including gradual growth. [DD-037](../decisions/DD-037-classic-cricket-rewards.md) · [DD-038](../decisions/DD-038-classic-ambient-board.md)

**Approval:** T-023 approved separately by Dev on 2026-12-21 for a new Session B with the model allocation below. Planning baseline `cb301c3` plus the linked Session A documents on `feature/t023-classic-crickets`.

**Status.** Done on 2026-12-23 after [Session A review and independent tests](../verification/T-023/README.md#session-a-independent-verification). [Worklog](../worklog/T-023-2026-12-23.md)

**Complexity:** Complex. Catch timing, tail occupancy and interpolation must agree for every plan. Dev selected subagent-driven stages, independent stage reviews and a whole-diff review.

**Approved allocation.** Session B uses Sol High for integration, engine rules, lifecycle and tests. Assign isolated drawing and simpler tests to Sol Medium implementation agents. Use Sol High for complex implementation agents and independent stage and whole-diff reviewers. Request `gpt-6.2-sol` with explicit high or medium effort for those roles. Session A retains Astra High for planning, independent review, testing and the worklog. These are requested profiles. Record actual runtime evidence separately.

## Requirement

In ordinary Classic, offer short chases for up to two roaming crickets alongside the apple. Each catch gives +2 points and two cells of gradual growth. Keep the V4 grass subtle and the V5 cricket easy to follow on both profiles.

## Steps

### Entry and constraints

- [x] In a new Session B, confirm task approval, model, checkout and local skills before marking the tracker In progress. Read the [PRD](../snake-math-prd.md#mode-1-classic-apple), [development approach](../snake-math-prd.md#development-approach), [Android handoff](../android-prototype-handoff.md), [architecture](../architecture.md#8-commands-ticks-and-concurrency), [design guide](../design-system/README.md), [tokens](../design-system/tokens.json), P-023 and both decisions. Preserve unrelated edits.
- [x] Follow Superpowers executing-plans, subagent-driven-development, test-driven-development and verification-before-completion. Use systematic-debugging for failures. Session A verified local Superpowers 7.1.0 at `C:/Users/ThinkPad/.codex/plugins/cache/openai-curated-remote/superpowers/7.1.0/skills/`. Recheck availability in Session B. Use one owner for integration and all device actions. No commits without authorization.
- [x] Keep rules in pure Kotlin and drawing in the existing Compose Canvas. No new dependencies, second logical loop or frame-driven decisions. Run the indicated focused tests before and after each change. Record the expected failing assertion or missing contract, then the passing result. Complete the chosen review at each boundary before dependent work.

### Interfaces and review focus

Use the existing `BoardSize`, `GridPoint` and `(Int) -> Int` bounded choice contract. Add these internal contracts in the owning steps. Keep the public apple-only overload usable by trailing-lambda callers.

```kotlin
// CricketRules
fun advanceWindow(group: CricketGroup, activeMillis: Long, board: BoardSize,
    snake: List<GridPoint>, apple: GridPoint, chooseIndex: (Int) -> Int): CricketGroup
// ClassicEngine
fun tick(state: ClassicState, activeMillis: Long, chooseApple: (Int) -> Int,
    chooseCricket: (Int) -> Int, chooseHop: (Int) -> Int): ClassicState
```

Review five cases across stages. A late wake must not resample a group. An expiry must not erase a committed catch. Growth must not replace the apple or let the head enter a held tail. Pause must preserve both clocks. Normal launches must enable this feature while replays remain unchanged.

### 1. Schedule and place crickets

- [x] Add `CricketRulesTest` in the core game tests. In `appearanceAndCountBoundaries` exhaust the two 0–99 inputs on a board with room. Assert `counts == listOf(5000, 4000, 1000)` for none, one and two. Assert that appearance 49 succeeds, 50 misses without a second draw, count 79 gives one and 80 gives two. In `windowsUseAbsoluteActiveTime` cover 14,999, 15,000, 24,999, 25,000 and 30,000 ms, repeated calls within a window, a late wake and an entirely skipped window. Run the core tests below and confirm red.
- [x] Add immutable `Cricket` and `CricketGroup` values in `core/model/Cricket.kt`. Include stable identity, source and target, hop step, facing, next check time and expiry. Own defensive copies of lists. Add `CricketRules.advanceWindow(group, activeMillis, board, snake, apple, chooseIndex): CricketGroup` in `core/game/CricketRules.kt`. Use absolute 15,000 ms deadlines and 10,000 ms windows, with one roll at most for the latest unexpired due window. Expire old groups before replacement. Empty groups still remember the next deadline.
- [x] In `scarceCellsLimitTheGroup` force a pair with zero, one and two open cells. Check unique uniform choices without replacement, including edge cells. No filtering by accessibility. Prove that neither apple nor snake is displaced. Implement placement and rerun core tests to green.

### 2. Commit hops, catches and growth together

- [x] Add `ClassicCricketTest`. Check `wrappedCatchLeavesAppleInPlace` with a head crossing an edge. Assert after the catch `score == 2`, `snake.size == initialSize + 1`, `pendingGrowth == 1`, same apple and no apple draw. On the next safe empty move assert length +2, unchanged score and zero pending. Cover consecutive catches (+4, +4 after growth), apple then cricket and the reverse (+12, +3), and a lethal second move retaining earned points. Confirm red.
- [x] Extend `ClassicState` with group and pending growth. Extend `PlannedMove` with apple or cricket identity, keeping `grows` as the single tail decision. Preserve current constructors and the existing two-argument `ClassicEngine.tick` for legacy fixtures. Add a timed overload taking the active milliseconds and independent bounded random choices for apples, cricket checks/placement and hops. Share one commit path. Use fixed planned outcomes, with collision first. Accumulate earned growth and spend at most one on success. No score or apple draw for deferred growth alone.
- [x] Add failing `reservedPathsDoNotCross`, `sourceThenLandingDefinesTheCatch` and `blockedCricketJumpsInPlace` tests. Exercise all eight directions, no cricket wrap, diagonal side clearance, conflicting hops in stable identity order, staggered starts and head priority. Assert a visual crossing alone earns zero. On a head targeting the source at takeoff, keep the cricket there for collection.
- [x] In `CricketRules` plan two airborne and two grounded ticks, starting the second cricket two ticks later. Compute the wrapped head destination before selecting legal hops. Exclude occupied and reserved paths on takeoff. On the first flight commit use the source, on the second use the landing cell. Keep the same identity through both. Fix each interval’s outcome before drawing. Test `plannedCatchWinsAtExpiry` at 25,200 ms with a surviving partner. Score once, then expire the partner. Never change a plan on a late swipe.
- [x] Verify `pendingGrowthMakesTailLethal` against the non-growing control. Check that an apple replacement can select a reserved cell, removing only the conflicting cricket without points. Force final-cell completion with pending growth and assert no replacement, rolls or stale growth. Recheck [DD-015](../decisions/DD-015-classic-spawning-without-relocation.md), history ordinals and existing pure engine tests. Run the core tests to green.

### 3. Integrate the active clock and isolate replays

- [x] In `GameViewModelTest` drive an injected clock and controlled rolls. Verify `pauseAcrossDeadline`, `lateWakeDoesNotReplayChecks`, `frozenHopSurvivesResume`, `retryClearsGrowthAndClock` and `legacyOwnerDoesNotSpawn`. Include stale session commands, background, owner clearance and repeated resumes. Run the owner tests to confirm red.
- [x] In `GameViewModel` accumulate monotonic foreground running time from the first valid swipe separately from the clamped `GameInterval`. Use the existing commit loop and one immutable publication. Preserve the partial interval on pause. Use the first commit at or after each deadline. At ideal 240 ms spacing, assert checks at 15,120 and 30,000 ms and first expiry at 25,200 ms. Never advance multiple cells on a late wake.
- [x] Pass independent injectable randomness through the ordinary Classic factory in `SnakeMathNavHost`. Read `classicRendererSession(true).runId` in composition before constructing the owner. Opt in for ordinary launches only. Leave explicit experiment sessions, direct replay owners and legacy board fixtures on their existing path. Represent disabled play separately from an enabled empty group. Provide stable per-round grass data to presentation without consuming apple or cricket draws. Rerun the owner tests to green.

### 4. Draw the agreed board and verify play

- [x] Write `ClassicAmbientBoardTest` for deterministic artwork and placement on both profiles and `ClassicCricketScreenTest` for normal navigation, controlled catches, HUD/results, pause, retry and experimental isolation. Confirm the missing behavior in a focused JVM or connected run. Assert the two body growth intervals agree with render history and the existing collision freeze.
- [x] Prepare grass and cricket artwork once per relevant size/style in `ClassicAmbientDrawing.kt`. Use [DD-038](../decisions/DD-038-classic-ambient-board.md) colors, opacity, speeds, shape, counts and shadow. Derive stable edge positions and phases per session in `ClassicAmbientBoard.kt`. Exclude current and swept snake cells, apple, and cricket paths from visible grass, including at seams. Restore grass when clear. No per-frame random calls or asset creation.
- [x] Pass optional drawing state through `ClassicGameScreen` to `GameBoard`. Draw once in clipped grid coordinates before snake copies. Reuse the existing interval fraction for the arc and ground shadow. Preserve facing on vertical hops, mirror horizontal direction, align endpoints and freeze on pause. Keep HUD composition at tick cadence. Keep the separate pacing implementation out of main.
- [x] Rerun focused checks and the full matrix below. Inspect ordinary play and deterministic zero/one/two-cricket states at phone portrait and tablet landscape play size. Check readable targets, movement near seams, pause mid-hop, resume, catch growth, retry and frozen results. Record profile, build, commands, outcomes and gaps. A browser study cannot establish native acceptance.

### 5. Review and report

- [x] Address review findings and rerun affected checks. Inspect the whole diff including untracked files. Link evidence from `docs/verification/T-023/README.md`. Add a **Session B report** here under Steps and link it from the tracker. Include base, changes, red/green results, skips, failures, agents, dates, model evidence, limitations and suggested Session A checks. Keep acceptance open for Session A. Return even if blocked.
- [x] Session A independently checks the actual diff and reruns relevant tests. Return findings to B before writing the dated worklog and updating acceptance. No implementation work in this planning session.

### Verification commands

Run from the repository root. The first two commands are focused red/green runs. The next two verify builds, unit regressions, test APKs, release isolation and lint. Run the final two separately on each available Studio-visible emulator, with no physical phone targeted. Keep test reports before switching profiles.

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "*Classic*Test" --tests "*Cricket*Test" --tests "*RenderHistoryTest" --console=plain
.\gradlew.bat :app:testDebugUnitTest --tests "*GameViewModelTest" --tests "*GameIntervalTest" --console=plain
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:assembleRelease :app:testDebugUnitTest :app:lintDebug --console=plain
.\gradlew.bat -PsmPacing=true :app:assemblePacing :app:assemblePacingAndroidTest :app:testPacingUnitTest :app:lintPacing --console=plain
.\gradlew.bat :app:connectedDebugAndroidTest --console=plain
.\gradlew.bat -PsmPacing=true :app:connectedPacingAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.acp.snakemath.core.ui.drawing.PacingBoardTest" --console=plain
```

Expect passing builds and tests and zero lint errors. Report any exact [ISS-024](../issues/ISS-024-tablet-visible-shading-pixel-parity.md) recurrence separately. Investigate every new failure. Respect [ISS-027](../issues/ISS-027-pacing-qualification-opening-markers.md). No recorder, replay series, qualification or physical-device automation.

### Session B report

**Baseline and changes.** `feature/t023-classic-crickets` at `cb301c3` plus uncommitted implementation. `Cricket`, `CricketGroup` and `CricketRules` own absolute schedules, free-cell placement and frozen hop reservations. `ClassicEngine` separates planned catches and apple collection from growth and tail occupancy. `GameViewModel` publishes the existing movement interval alongside running foreground time, and `SnakeMathNavHost` enables the new owner only for regular Classic. `ClassicAmbientBoard`, `ClassicAmbientDrawing`, `GameBoard` and `ClassicGameScreen` draw the seeded grass and cricket phases inside the existing Canvas. New core, drawing and screen tests and extensions to `GameViewModelTest` and `RenderHistoryTest` cover rules, clocks, visual inputs and native behavior. Existing planning and unrelated user changes were preserved.

**Runtime and accounting.** One Session B conversation across December 21–22, 2026, Singapore time. Requested Sol High for the controller, complex implementation and independent reviews, and Sol Medium for drawing. Local turn-context records confirm `gpt-6.2-sol` high for the controller, schedule, engine and owner implementers and the five staged/whole-diff reviewers. The drawing implementer ran `gpt-6.2-sol` medium. The owner stage was interrupted by a usage limit on December 21 and resumed on December 22 at the same model and effort. Local Superpowers 7.1.0 was verified. Token accounting for the whole work unit is unknown.

**Evidence.** The [verification report](../verification/T-023/README.md) records stage-specific red/green runs, final offline builds, test counts, lint, variant isolation and native checks. The four stage reviews approved scope and quality. The independent whole-diff review found that the cricket silhouette clipped at the top-row apex. The drawing implementer added a failing clearance regression and capped the apex for hops that stay in the top row. Scoped re-review approved the fix. Final offline checks passed with 155 debug JVM tests, 124 pacing JVM tests and 0 lint errors in either variant. The Studio phone full debug suite passed with seven intentional opt-in assumptions before the drawing follow-ups. The corrected build passed all three focused cricket tests and all four pacing board tests on the phone. The corrected still shows the full top-row silhouette. Ordinary phone movement, border wrap, pause and resume were checked.

**Session A checks.** Review the actual uncommitted paths against P-023 and DD-037/038, rerun the relevant JVM/build checks, and inspect the native evidence before accepting the task and writing the worklog. Landscape connected checks, deterministic stills and ordinary play require the Studio-visible Pixel Tablet API 36. [ISS-024](../issues/ISS-024-tablet-visible-shading-pixel-parity.md) remains open pending a tablet observation.

### Session A acceptance

The reviewed checkout matched all 18 app and test paths and five APK hashes. Both profiles passed the cricket tests, ordinary play checks and controlled visual review. Session A reran builds, lint, both JVM suites and connected checks on the final APKs. The tablet debug suite exited 1 with only the exact inherited [ISS-024](../issues/ISS-024-tablet-visible-shading-pixel-parity.md) mismatch. [Independent evidence](../verification/T-023/README.md#session-a-tablet-checks) · [Worklog](../worklog/T-023-2026-12-23.md)

## Definition of done

- [x] Both regular Classic profiles use the approved board and conditional 50/40/10 distribution with a two-cricket cap. No appearance before 15 active seconds. Ten-second windows and 15-second checks survive pause and delay without drift.
- [x] Deterministic tests prove movement, landing, expiry ties, score, accumulated growth, tail collision, apple priority and full-board completion. No new input, clock or render loop.
- [x] Zero, one and two crickets, ambient grass, edge crossings, catches and lifecycle transitions pass native review on both profiles. HUD and final score reflect catches.
- [x] Replays and A–E scenes keep their baseline behavior. Build, lint, JVM, connected and visual evidence distinguish new results, inherited failures and unavailable checks.
- [x] Session B report and Session A independent review, tests and worklog are linked. Partial acceptance stays explicit.

## Existing behaviour that must not change

Preserve [DD-019](../decisions/DD-019-classic-session-lifecycle-and-back.md), the three-cell start, 240 ms steps, two-turn queue, reversal guards, wrapped snake, apple +10/+1, self-collision only, full-board completion, best-score placeholders, Home, MDAS, the reference renderer and experimental launch behavior.

## Files and lines that matter

Paths below use `app/src/<source>/java/com/acp/snakemath/` as the root. Line numbers refer to `cb301c3`.

| Source | Files | Responsibility |
|---|---|---|
| main | New `core/model/Cricket.kt`, `core/game/CricketRules.kt` | Snapshot, deadlines, placement and movement |
| main | `core/model/ClassicState.kt:13`, `core/model/PlannedMove.kt:4`, `core/game/ClassicEngine.kt:27–86` | Fixed catch, score, growth and transition |
| main | `app/navigation/SnakeMathNavHost.kt:92–104`, `feature/game/GameViewModel.kt:19–140`, `feature/game/GameUiState.kt:8` | Ordinary launch selection, elapsed time and session data |
| main | New `core/ui/drawing/ClassicAmbientBoard.kt`, `core/ui/drawing/ClassicAmbientDrawing.kt`, existing `feature/classic/ClassicGameScreen.kt:101–119`, `core/ui/drawing/GameBoard.kt:29–142` | Prepared art, placement and one board pass |
| test | New `core/game/CricketRulesTest.kt`, `core/game/ClassicCricketTest.kt`, `core/ui/drawing/ClassicAmbientBoardTest.kt`. Extend `feature/game/GameViewModelTest.kt` and `core/ui/drawing/RenderHistoryTest.kt` | Deterministic cases above |
| androidTest | New `feature/classic/ClassicCricketScreenTest.kt` | Native integration and review fixtures |

Read `core/game/ClassicAppleSpawner.kt`, `feature/game/ClassicGameRoute.kt`, `core/ui/drawing/RenderHistory.kt` and the pacing source’s `core/ui/drawing/PacingSprites.kt` for existing contracts. Leave T-022 fixtures and receipts intact.

## Reference

[Primary image · V5 browser study](previews/P-023-crickets-v5.png). Use the right board for the tuft shape, subtle colors, grounded shadows and cricket silhouette. The screenshot shows a heavy visual test. Live Classic uses at most two crickets and follows DD-037. Preserve native board geometry, head, apple and framing.

## Out of scope

MDAS gameplay, persistence (M4.6), sound, multipliers, new launch controls, renderer promotion, new recording attempts, resolving [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md), changing historical workloads, release publishing and commits.
