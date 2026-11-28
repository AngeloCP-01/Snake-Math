# T-007 Implement the Classic game engine

**Owner:** Dev, implementation assisted by Codex · **Created:** 2026-11-28 · **Source:** [P-007](P-007-classic-game-engine.md), Dev's instruction “draft the task” after scope/spawning review; [DD-015](../decisions/DD-015-classic-spawning-without-relocation.md).

**Status:** Approved by Dev on 2026-11-28 (“let start the implementation for docs\requirements\T-007-classic-game-engine.md”); Done in Session B. Dev subsequently authorized commit, push and a PR to `main` after review of the fixes. [Final publication checks](../verification/T-007/publication/README.md) passed with zero actionable review findings. Merge remains with Dev. Requested execution profile `sol-high`; exact runtime model/profile mapping remains unverified.

**Session B result (2026-11-28):** M2.1–M2.8 verified: assembly, 38 JVM tests and lint passed (0 errors / 20 baseline warnings), including the [user review follow-up](../verification/T-007/review-followup/README.md). Final independent review found zero actionable issues; minor [ISS-010](../issues/ISS-010-classic-state-construction-contract.md) remains accepted non-blocking debt. Implementation commit [`fba991e`](https://github.com/AngeloCP-01/Snake-Math/commit/fba991e) is pushed and [PR #6](https://github.com/AngeloCP-01/Snake-Math/pull/6) is open to `main`; merge is reserved for Dev. [Worklog](../worklog/T-007-2026-11-28.md), [publication verification](../verification/T-007/publication/README.md). The planning/accounting handoff below preserves the Session A snapshot; the worklog carries the implementation/review accounting. No native gameplay acceptance is claimed.

**Complexity / recommended execution profile:** **Complex — `sol-high`.** Planned versus committed movement, two queued turns, wrapped collisions, tail occupancy and terminal spawning interact. Recommend inline execution with Superpowers `executing-plans`, `test-driven-development`, `verification-before-completion` and `systematic-debugging` for failures. No delegated implementation is selected. Requested planning profile `sol-high`; exact main runtime model/profile mapping unknown.

**Dependencies:** Existing single `:app` module and namespace `com.acp.snakemath`; [DD-005 packages](../decisions/DD-005-package-structure.md). T-006 is merged in local history at `bacb4db`; the session baseline was `main` at `e05b4b6`. Preserve current planning/guidance changes and the existing toolchain. [DD-009](../decisions/DD-009-m17-navigation-foundation.md) retains non-playable destinations. [ISS-006](../issues/ISS-006-t005-native-acceptance-gaps.md) and [ISS-009](../issues/ISS-009-native-capture-interruption.md) remain open and do not prevent pure engine work.

**Local skills / accounting handoff:** Superpowers **7.0.1**, Windows root `C:/Users/ThinkPad/.codex/plugins/cache/openai-curated-remote/superpowers/7.0.1/skills/`. Brainstorming/writing-plans were read locally; Session B's executing-plans, test-driven-development, verification-before-completion and systematic-debugging files were found. The implementer must read them and their required resources in Session B. One known contributing user conversation covers this proposal/task review on 2026-11-28; one read-only proposal builder context requested `gpt-6.2-sol`/high, independently unverified runtime. No implementation session, native result or whole-unit correction/wait measurement is recorded here.

**Plan self-review (2026-11-28):** Checked P-007/M2 coverage, API/type consistency, step dependencies and all five review-focus cases. Validated the four written synthetic fixtures for bounds, uniqueness, wrapped adjacency, heading and their intended blocked-path/tail/full-board conditions; all passed. Local record links and template sections were checked. These are document/fixture checks, not executed Kotlin tests, builds or native evidence.

## Requirement

Deliver the pure Kotlin Classic rules engine for **M2.1–M2.8**, with deterministic JVM tests. It owns fixed-grid movement, stable move plans, validated direction queues, random unoccupied-cell apples, +10/growth, wrapped self-collision, the vacating-tail exception and successful full-board completion. The snake stays in place when spawning; finding a path to the apple is the player's responsibility.

**Architecture and constraints:** Keep models in `core/model/` and transitions in `core/game/`, inside the existing module. Engines consume immutable values and explicit commands and return new snapshots; they own no mutable session, Android/Compose/resource types, persistence, flow, timer or coroutine. Use the existing Kotlin/JVM/JUnit configuration. Add no dependencies, Gradle modules, UI or generalized MDAS engine. State collections use owned read-only lists: copy caller-supplied collections at creation and allocate updated lists rather than mutating earlier snapshots.

**Task-review engineering recommendations:** These make the plan concrete; they are covered by eventual T-007 approval. Use head-first snake order; phone pose `(7,8)` through `(2,8)` and tablet pose `(11,8)` through `(6,8)`, each six horizontal cells facing right. Use a pure `create` / `turn` / `tick` API, four Classic statuses and the snapshot/plan fields below. Use row-major free-cell enumeration with an injected index chooser. Tick duration stays with the future loop; its existing 240ms baseline is not a timer or delay inside this engine.

## Steps

**Review focus / test coverage:**

- A turn arriving after an interval starts must affect a future plan only — step 4, `lateTurnLeavesActivePlanUnchanged`.
- A wrapped destination can be body, vacating tail or apple — steps 4/5, separate tests for all three, on both production profiles where applicable.
- Spawning after collection must keep the grown pose and queued turns; only subsequent planning consumes one turn — step 5, `collectionKeepsGrowthAndPlansOneQueuedTurn`.
- A body-enclosed head does not trigger rescue or restrict the apple candidates — steps 3/5, `spawnIncludesCellsBlockedOffFromHead` and `trappedHeadLosesOnlyOnCollisionCommit`.
- The final apple must yield growth/+10 and completion without another random choice; terminal input cannot revive it — step 5, `lastAppleCompletesWithoutAnotherChoice` and terminal no-op cases.

1. **Confirm the approved scope and baseline in the new implementation session.**
   - [x] Read P-007, this task and DD-015; verify separate T-007 approval and the execution profile before code changes. Read the linked PRD development approach and architecture transition sections.
   - [x] Inspect branch/status/build files. Preserve the existing documentation changes. Use a suitable `feature/m2-classic-engine` branch/isolation when useful; follow the installed worktree skill if isolation is needed. Mark T-007 In progress in the tracker only when approved implementation begins.
   - [x] Run the baseline `./gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` on Windows. Record actual results and diagnose failures before attributing them to this task. No dependency/toolchain upgrades are included.

2. **Define grid/configuration and immutable round values, test first — M2.1.**
   - [x] Add failing `BoardSizeTest` and `ClassicConfigTest` tests for the two exact profiles/poses, four wrapped neighbors, contiguous unique in-bounds starting cells, and caller-list mutation after configuration. Use the project's existing JUnit 4 style; the engine-creation alias test belongs to step 3.
   - [x] Run `./gradlew.bat :app:testDebugUnitTest --tests '*BoardSizeTest' --tests '*ClassicConfigTest'`; confirm RED comes from the missing/incorrect capability. Once symbols exist, ensure edge-case failures are assertion failures rather than setup failures.
   - [x] Implement these values in the exact files listed below:
     - `GridPoint(x: Int, y: Int)`; `Direction` = `UP`, `RIGHT`, `DOWN`, `LEFT`, with integer deltas and `opposite()`.
     - `BoardSize(columns: Int, rows: Int)` with `contains(point: GridPoint): Boolean` and `neighbor(point: GridPoint, direction: Direction): GridPoint`. Neighbor movement wraps before returning; require dimensions at least 2 and an area representable by the chosen integer cell count.
     - `ClassicConfig(board: BoardSize, initialSnake: List<GridPoint>, initialDirection: Direction)`, with `phone()` / `tablet()` companion factories for the exact poses above. Validate at least two starting cells and at least one free cell, unique/in-bounds cells, wrapped cardinal adjacency, and a heading that leads from the neck toward the head. Synthetic test configs may use smaller boards/poses; no device-selection API is added.
     - `ClassicStatus` = `READY`, `RUNNING`, `GAME_OVER`, `COMPLETED` and `ClassicState(config, snake, direction, pendingTurns, apple, score, status, plannedMove)` in `ClassicState.kt`. Types: config `ClassicConfig`, snake `List<GridPoint>`, direction `Direction`, pendingTurns `List<Direction>`, apple `GridPoint?`, score `Int`, status `ClassicStatus`, plannedMove `PlannedMove?`.
     - `PlannedMove(direction: Direction, destination: GridPoint, grows: Boolean, hitsBody: Boolean)` in `PlannedMove.kt`.
   - [x] Document direction as the last committed heading, except GAME_OVER records the attempted heading while retaining the last valid body; during an interval the active heading is `plannedMove.direction`. Snake order is head first. RUNNING has exactly one plan; READY/terminal states have none. READY/RUNNING/GAME_OVER retain one apple outside the body; COMPLETED has none. Terminal states have an empty queue. No PAUSED state or general event framework is added.
   - [x] Re-run the focused tests until GREEN. Config rejects invalid construction with a clear argument error; gameplay commands below use no-op behavior instead. Do not treat synthetic config validation as player-facing UI.

3. **Implement finite apple selection and ready-round creation, test first — M2.4.**
   - [x] Add RED tests in `ClassicAppleSpawnerTest` for empty candidates, exactly one free cell, first/last candidate, all candidate indices, and body occupancy. Add `ClassicEngineTest.createStartsReadyWithOneApple` for each production profile.
   - [x] Implement `internal object ClassicAppleSpawner` with `spawn(board: BoardSize, snake: List<GridPoint>, chooseIndex: (Int) -> Int): GridPoint?`. Enumerate **all** unoccupied cells by increasing y, then x; call the chooser once with candidate count. Return null without calling it if the board is full. Require the returned index to be within bounds; the production adapter can later supply a random bounded integer. No flood fill, reroll loop or pose changes.
   - [x] Implement stateless `object ClassicEngine` with `create(config: ClassicConfig, chooseIndex: (Int) -> Int): ClassicState`. Copy the configuration/initial pose into owned state, set score 0, direction to the configured heading, status READY, no plan/turns and exactly one apple. Add an assertion that later changes to caller-supplied collections cannot rewrite the created round. Synthetic full-board completion is tested by a final movement, not by an invalid full starting config.
   - [x] Include this explicit blocked-path fixture, head first on a 5 × 5 board: `[(2,2),(2,1),(3,1),(3,2),(3,3),(2,3),(1,3),(1,2),(1,1),(1,0),(2,0)]`, heading DOWN. The head's four neighbors are occupied, but choosing index 0 must place an apple at `(0,0)` and leave the body unchanged. It is a valid spawn even though the head is trapped.
   - [x] Run `./gradlew.bat :app:testDebugUnitTest --tests '*ClassicAppleSpawnerTest' --tests '*ClassicEngineTest'`; verify RED then GREEN for each implemented behavior. A counting/failing chooser checks that selection happens only when an apple is needed.

4. **Implement input validation, stable plans and ordinary ticks, test first — M2.2/M2.3.**
   - [x] Add failing tests for READY tick no-op, first right/up/down starting and first left rejection on the default rightward pose; zero position/score changes before commit; full/repeated/reverse queue input; late input and one-turn-per-boundary handling. Add all four edge and corner-adjacent wrap cases for both board profiles.
   - [x] Implement `ClassicEngine.turn(state: ClassicState, direction: Direction): ClassicState`. In READY, reject the opposite starting direction; an accepted first command sets RUNNING and plans that requested direction immediately without moving the cells. In RUNNING, compare against the last queued direction, or active plan direction if empty. Ignore identical/opposite directions and input beyond two queued turns. Accepted turns append to a new queue and preserve the active plan. Terminal commands are no-ops.
   - [x] Implement `ClassicEngine.tick(state: ClassicState, chooseIndex: (Int) -> Int): ClassicState`. READY/terminal tick is a no-op. RUNNING commits its fixed plan once, then, if still RUNNING, consumes at most one queued direction to plan the next interval; otherwise keep traveling in the just-committed direction. Planning computes the wrapped destination, collection/growth and collision but does not change cells, score or apple. Do not recompute the active plan from late turns.
   - [x] On an ordinary safe commit prepend the destination, drop the old tail, set the committed direction and retain score/apple. Never call the chooser. Keep two queued turns independent of the already active plan.
   - [x] Use a test equivalent to the following for the stable-plan contract (an apple is selected at `(0,0)` by the first chooser):

     ```kotlin
     val ready = ClassicEngine.create(ClassicConfig.phone()) { 0 }
     val running = ClassicEngine.turn(ready, Direction.RIGHT)
     val queued = ClassicEngine.turn(running, Direction.UP)
     assertEquals(running.plannedMove, queued.plannedMove)
     assertEquals(ready.snake, queued.snake)
     val moved = ClassicEngine.tick(queued) { error("No new apple needed") }
     assertEquals(GridPoint(8, 8), moved.snake.first())
     assertEquals(Direction.UP, moved.plannedMove?.direction)
     assertEquals(emptyList<Direction>(), moved.pendingTurns)
     ```

   - [x] Run `./gradlew.bat :app:testDebugUnitTest --tests '*ClassicEngineTest'`; establish RED→GREEN for the input/ordinary-movement slice before adding collection and terminal outcomes. Assert old snapshots and supplied lists remain unchanged across multiple subsequent turns/ticks.

5. **Complete collection, collision and terminal transitions, test first — M2.5–M2.7.**
   - [x] Add failing tests for safe interior/wrapped collection, +10/exactly one-cell growth, no tail advance on growth, body collision, legal non-growing tail entry, wrapped body/tail checks, no rescue, final apple and repeated terminal commands.
   - [x] Implement an internal pure helper in `ClassicEngine.kt`: `hitsClassicBody(snake: List<GridPoint>, destination: GridPoint, grows: Boolean): Boolean`. A growing move checks every body cell; a non-growing move excludes only the current tail. Exercise the growing-tail case directly through this helper: a valid Classic apple cannot occupy the tail, so do not invent an apple-on-body state merely to reach that branch.
   - [x] On a lethal plan's commit, set GAME_OVER and the attempted heading, keep the last valid body/score/apple, clear plan/queue and call no chooser. A planned collision alone does not end the round early; a first swipe into an occupied destination starts RUNNING and loses at its first explicit tick. No relocation, new READY state or rescue occurs.
   - [x] On a safe collection, prepend the destination and retain the old tail, add exactly 10, then check full board **before** replacement spawning. Full coverage yields COMPLETED, no apple/plan/queue and no chooser call. Otherwise select one replacement apple from the grown occupancy and plan the next move using the normal queue rule.
   - [x] Pin the tail rule with a 4 × 4 fixture, head first: `[(1,1),(1,2),(2,2),(2,1)]`, heading UP. A first RIGHT enters the current tail legally without growth. The helper reports a hit for that same destination when `grows = true`. Add a wrapped-tail version `[(0,1),(0,2),(3,2),(3,1)]`, heading UP, first LEFT; it also moves legally.
   - [x] For `collectionKeepsGrowthAndPlansOneQueuedTurn`, use an active RIGHT move collecting ahead with queued `[UP, LEFT]`: after commit, length increases by one, score by 10, the new plan is UP and queue is `[LEFT]`. Assert the grown body persists. Spawning did not reset heading/queue; the UP plan is normal next-interval consumption.
   - [x] For `lastAppleCompletesWithoutAnotherChoice`, use a 4 × 3 board and head-first snake `[(1,0),(1,1),(0,1),(0,2),(1,2),(2,2),(3,2),(3,1),(2,1),(2,0),(3,0)]`, heading UP. Its only apple cell is `(0,0)`; first LEFT then tick must produce length 12, score 10 and COMPLETED. Supply a throwing chooser to that tick, and assert subsequent turns/ticks return the terminal snapshot unchanged.
   - [x] Reuse the step-3 trapped-head fixture: creation succeeds with the apple at `(0,0)` and no relocation; first DOWN has a collision plan but stays RUNNING until tick; tick gives GAME_OVER with the original pose. Empty space elsewhere neither completes nor ends the round independently of that collision.
   - [x] Re-run focused engine/spawner tests to GREEN, then all JVM tests. Use a finite deterministic scripted turn sequence on each real board profile to assert bounded coordinates, unique contiguous head-first occupancy, score/length changes, fixed config and apple exclusion until terminal. No timing, performance or solvability claim follows from that sequence.

6. **Review, verify and record the authorized result — M2.8 throughout.**
   - [x] Self-review the actual diff against P-007, DD-015 and this task: cover all review-focus cases and every definition-of-done item. Follow any review required by the applicable execution skill; broader delegation is not implicitly authorized. Keep new substantive product questions outside implementation until reviewed.
   - [x] Run `./gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`; inspect actual reports, test counts and warnings. Build results may differ from T-006 after the separate existing toolchain commit; report actual failures without silently upgrading the stack.
   - [x] Inspect new domain imports: `rg -n '^import ' app/src/main/java/com/acp/snakemath/core/model app/src/main/java/com/acp/snakemath/core/game`. Verify no Android/Compose/resources/persistence/UI/coroutine/time dependency. Run `git diff --check` and inspect changes outside the listed files. No connected/device suite is required for a domain-only change; if integration files change, reassess scope and verification first.
   - [x] Write `docs/worklog/T-007-YYYY-MM-DD.md` from the unchanged worklog template, record RED→GREEN/final results, model/session accounting from this handoff, exact limitations and next handoff. Store command logs/test summaries under `docs/verification/T-007/` when useful. Create a numbered issue only for an actual unresolved defect/limitation.
   - [x] Update this task's checkboxes/status and the tracker against evidence. M2 items may be complete when their criteria pass; M1's native gaps remain open. Hand off M3 planning without implementing rendering. Commit/push only if separately authorized; no commit is a required completion criterion here.

## Definition of done

- [x] M2.1: Both production profiles create six-cell, right-facing READY rounds at the exact agreed task poses, with score 0, one free-cell apple and no plan/queue. Invalid config is rejected and external list changes cannot rewrite a created round.
- [x] M2.2: Each RUNNING tick commits exactly one previously planned cell move. All four edge wraps and corner-adjacent turns work on 12 × 16 and 20 × 16 boards; earlier snapshots remain unchanged.
- [x] M2.3: First valid input starts planning; reversal does not start READY. RUNNING accepts at most two useful queued turns, ignores duplicates/reversals/overflow, preserves the active plan and consumes at most one turn per boundary.
- [x] M2.4: Every unoccupied cell is eligible for one randomly selected apple, including behind a blocked path; enumeration is finite, chooser indices are validated and full-board selection does not call randomness. No spawn relocates/shortens the snake, resets its direction or clears turns.
- [x] M2.5/M2.7: Each collected apple adds exactly one cell and +10 once. Ordinary moves retain length/score. Existing apples remain fixed until collection/terminal; replacement selection uses the grown body.
- [x] M2.6: Wrapped/interior self-hit ends on commit and retains a valid frozen pose. Non-growing vacating-tail entry succeeds; the pure collision helper blocks the same tail when growing. Borders and blocked paths alone do not end a round.
- [x] Final collection completes a full board with the final +10/growth, no further apple/plan/turns or random choice. GAME_OVER/COMPLETED reject further movement/input; no automatic rescue or relocation exists.
- [x] M2.8: Focused RED→GREEN receipts and final assembly/all JVM tests/lint results are recorded, along with import/diff review. Invariants, blocked-path spawning, late turns, queue retention and both terminal outcomes have deterministic tests. No native gameplay acceptance is claimed.
- [x] Progress/worklog accounting is accurate, all existing source/navigation/assets/build configuration is preserved, and unresolved inherited checks stay open. The engine is ready for a separately planned M3 renderer, without a playable screen added by this task.

## Existing behaviour that must not change

- Home's bounded no-scroll composition, dual labeled unavailable bests, tighter title, native controls and forest styling.
- Home → Modes → Classic placeholder and Home → Modes → Difficulty → MDAS placeholder; parent-owned Easy/default/visit retention, Back/stale-action guards and fresh-process Home. No engine is attached to navigation yet.
- Classic wraps across borders, loses only on self-collision, grows one cell/+10 and wins on a full board. DD-015's no-relocation policy is authoritative over historical browser spawning.
- MDAS rules, difficulty definitions and deferred numerical bounds; all prepared visual/loading review statuses.
- Existing SDK/JVM/dependency/toolchain configuration, unrelated working changes and M1 evidence limits. No stored data or assets change.

## Files and lines that matter

All production paths below are under `app/src/main/java/com/acp/snakemath/`; test paths mirror them under `app/src/test/java/com/acp/snakemath/`.

| Action | Exact relative path | Responsibility |
|---|---|---|
| Create | `core/model/GridPoint.kt` | Integer cell coordinate |
| Create | `core/model/Direction.kt` | Cardinal deltas/opposite direction |
| Create | `core/model/BoardSize.kt` | Bounds and wrapped neighbor |
| Create | `core/model/ClassicConfig.kt` | Validated owned initial pose and phone/tablet factories |
| Create | `core/model/ClassicState.kt` | Immutable Classic snapshot/status |
| Create | `core/model/PlannedMove.kt` | Stable next-interval move outcome |
| Create | `core/game/ClassicAppleSpawner.kt` | Finite free-cell selection |
| Create | `core/game/ClassicEngine.kt` | Stateless create/turn/tick and collision helper |
| Create tests | `core/model/BoardSizeTest.kt`, `core/model/ClassicConfigTest.kt` | Profiles, wrap, config/alias validation |
| Create tests | `core/game/ClassicAppleSpawnerTest.kt`, `core/game/ClassicEngineTest.kt` | Placement and transition behavior; small fixture helpers stay in the tests |

Existing [GameEntryConfig](../../app/src/main/java/com/acp/snakemath/core/model/GameEntryConfig.kt), [GameMode](../../app/src/main/java/com/acp/snakemath/core/model/GameMode.kt) and [MdasDifficulty](../../app/src/main/java/com/acp/snakemath/core/model/MdasDifficulty.kt) remain untouched; round state is not a navigation argument. Existing [app build](../../app/build.gradle.kts) and [version catalog](../../gradle/libs.versions.toml) already supply JUnit 4.13.2 and need no dependency changes.

Records to update/create in Session B: this task, [tracker](../task-tracker.md), `docs/worklog/T-007-YYYY-MM-DD.md` using [TEMPLATE-worklog](../worklog/TEMPLATE-worklog.md), and a focused verification index/logs if needed. Do not modify templates. Exact implementation date determines the worklog filename.

## Reference

- [P-007 agreed proposal](P-007-classic-game-engine.md) and [DD-015 accepted spawning rule](../decisions/DD-015-classic-spawning-without-relocation.md).
- [PRD Classic rules](../snake-math-prd.md#mode-1-classic-apple), [collision rules](../snake-math-prd.md#38-collision-detection), [development approach](../snake-math-prd.md#development-approach), [M2 roadmap](../snake-math-prd.md#milestone-2--classic-game-engine).
- [Architecture §6](../architecture.md#6-domain-state-and-transition-contract), [§8](../architecture.md#8-commands-ticks-and-concurrency) and [handoff](../android-prototype-handoff.md#gameplay-baseline-to-port). Their future shared modes, lifecycle/events and rendering APIs remain outside this task; DD-015 supersedes the browser's reset/reachability behavior.
- [Existing JVM test style](../../app/src/test/java/com/acp/snakemath/core/model/GameEntryConfigTest.kt), [DD-005](../decisions/DD-005-package-structure.md), [DD-009](../decisions/DD-009-m17-navigation-foundation.md), [ISS-006](../issues/ISS-006-t005-native-acceptance-gaps.md), [ISS-009](../issues/ISS-009-native-capture-interruption.md).
- **Primary screen image:** Not applicable — this task adds no screen or drawing. M3 will select renderer references; existing smooth-joins v3 artwork remains approved and untouched.

## Out of scope

- Gameplay UI, Canvas/interpolation/route history, new art, animations, gestures, Android device classification or orientation changes.
- Game ViewModel, real loop/tick scheduling, pause/resume/restart commands, lifecycle, audio, feedback events or results.
- MDAS state/math/lives/placement, difficulty bounds, repositories, preferences/best scores or persistence.
- Reachability filtering, snake relocation, trapped-pose recovery, guaranteed solvability, auto-navigation or difficulty progression.
- Dependency/toolchain/module changes, emulator/device/Studio acceptance closure, commits, PRs, merging or release without separate authorization.
