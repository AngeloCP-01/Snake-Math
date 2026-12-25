# T-027 Make MDAS playable

**Owner:** Dev with Claude · **Created:** 2026-12-23 · **Source:** [P-027](P-027-mdas-gameplay.md) · [DD-046](../decisions/DD-046-one-owner-for-both-modes.md) · [DD-047](../decisions/DD-047-mdas-round-lifecycle.md) · [DD-048](../decisions/DD-048-mdas-board-drawing.md) · [DD-052](../decisions/DD-052-letters-on-answer-apples.md) · Milestone 6, M6.1–M6.6

**Approval:** agreed on 2026-12-23 by Dev in advance, not yet read by Dev. The controlling session reviews this plan before work starts, then reviews and tests the result and writes the worklog.

**Status:** Closed as partial on 2026-12-24, see the [worklog](../worklog/T-027-2026-12-24.md). It needed [T-025](T-025-mdas-engine.md) and [T-026](T-026-saved-best-scores.md) finished and merged.

**Complexity:** Complex. It changes the shared game loop owner and the shared board drawing.

**Execution profile:** One subagent per task, in order, with a review after each. Use the local Superpowers 7.1.0 skills `executing-plans`, `test-driven-development` and `verification-before-completion`. Recommended: Sonnet at high effort to implement, Opus at high effort to review. Record the actual models in the worklog.

**Goal:** A player can play a full MDAS round, learn from mistakes, retry and keep a best score.

**Architecture:** One `GameViewModel` runs either mode through a small `RoundRules` interface. A new MDAS screen reads `MdasState` and draws the shared `GameBoard` with numbered apples.

**Tech stack:** Kotlin, Jetpack Compose and JUnit 4 as configured. No new dependency.

## Requirement

Choosing a level and pressing PLAY starts a real MDAS round with a question, three choices, three lettered apples, five hearts, feedback, pause, results and a saved best score. It stays smooth with a long snake in the debug and pacing builds.

## Global Constraints

- Agents do not commit, stage, push, stash or switch branches. Use the branch the controller has checked out.
- Leave `skills-lock.json` alone. Do not edit the PRD, `AGENTS.md`, the tracker or the design system.
- Use only `emulator-5554`. Never wipe, restart or start an emulator. One agent uses it at a time.
- The PC is short of memory. Run device tests with `adb shell am instrument` on short class lists. Keep every command under ten minutes. Do not build while timing.
- Do not change `core/game`, `core/math` or any rule, score or the 240 ms move.
- Do not change which renderer release uses, or what renderer experiment launches draw or record for Classic.
- Swipes only. No arrow buttons.
- Classic looks and behaves the same. Existing Classic tests pass unedited, except the field rename in Task 2.
- New text goes in `strings.xml`. Colors, sizes and text styles go in `core/ui/theme`.
- Tests never write to the app's real score file.
- Write each test first and see it fail for the expected reason.
- Known failures: [ISS-029](../issues/ISS-029-long-snake-mesh-edge-blending.md) (`longWrappingSnakeMatchesReference`, 5,466 pixels) and the occasional timeout in [ISS-030](../issues/ISS-030-dense-reference-capture-timeout.md). Do not change their limits.

## Review Focus

- The owner must never call `ClassicTrace` for an MDAS round. It would crash while a system trace is recording. (Task 2)
- The board must not move or resize when a question, message, score or heart changes. A resize shifts the picture and rebuilds the snake. (Task 3)
- The last wrong answer is a committed move. The head must not jump when results appear. (Tasks 2 and 4)
- MDAS must really use the mesh with culled copies in debug and pacing. (Tasks 1 and 5)
- A question and its three apples must always change together. (Task 3)

## Steps

Paths use `<main>`, `<debug>`, `<test>`, `<testDebug>` and `<androidTest>` for `app/src/<source set>/java/com/acp/snakemath`. Run commands in PowerShell from the repository root, except `measure.sh`, which needs Git Bash.

**Before Task 1,** confirm these exist as written in T-025 and T-026: `MdasEngine.create/turn/tick`, `MdasState`, `MdasConfig`, `AnsweredQuestion`, `AnswerPlacer.place`, `BestScoreRepository`, `scoresOrNull()`, `FakeBestScoreRepository`, `GameUiState.best`, the `bestScores` parameters of `GameViewModel` and `SnakeMathNavHost`, and `GameHeader(score, best, logo, onPause)`. If a name differs, use the real one and say so in the report. If something is missing, stop.

**Build and install for device tests:**

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest --console=plain
& $adb -s emulator-5554 install -r app\build\outputs\apk\debug\app-debug.apk
& $adb -s emulator-5554 install -r -t app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
```

**Run device tests.** Each step below gives the class list for `<classes>`:

```powershell
& $adb -s emulator-5554 shell am instrument -w -e class <classes> com.acp.snakemath.test/androidx.test.runner.AndroidJUnitRunner
```

### Task 1: Check the crossing snake and enlarge the labels (M6.2, M6.3)

Delivers readable lettered apples and pictures of a self-crossing snake in both renderers. No screen uses them yet.

**Files:**
- Modify: `<main>/core/ui/drawing/AppleDrawing.kt`, `<main>/core/ui/drawing/GameBoard.kt`
- Modify only if Step 5 says so: `<debug>/core/ui/drawing/ClassicMeshDrawing.kt`
- Test: create `<androidTest>/core/ui/drawing/CrossingCourses.kt`, `<androidTest>/core/ui/drawing/MdasBoardTest.kt`
- Evidence: create `docs/verification/T-027/README.md` and `docs/verification/T-027/stills/`

**Interfaces:**
- Consumes: `GameBoard`, `RenderApple(cell, label)`, `RenderHistoryReducer`, `SnakeRenderPose`, `WithClassicRendererExperiment`, `LocalClassicMeshObserver`.
- Produces:

```kotlin
// GameBoard.kt: new last parameter on both overloads. Null keeps "Snake game board".
description: String? = null

// androidTest CrossingCourses.kt
/** Head path by index. "interior" stays inside and crosses itself. "wrap" crosses itself and every edge. */
internal fun crossingCourse(course: String, board: BoardSize): (Int) -> GridPoint
internal fun crossingSnake(course: String, board: BoardSize, cells: Int): List<GridPoint>  // head first
```

- [x] **Step 1: Write the courses.** Each repeats a list of runs.

| Course | Start | Runs |
|---|---|---|
| `interior`, 106 moves per lap | (2,5) on phone, (6,5) on tablet | R7 D1 L7 D1 R7 D1 L7 D1 R7 D1 L7, U5, R1 D5 R1 U5 R1 D5 R1 U5 R1 D5 R1 U5 R1 D5, L7 U5 |
| `wrap` | (0,0) | R2 D3 |

  R7 means seven moves right. An offline script checked both on 2026-12-23. On the phone board the interior course stays in columns 2–9 and rows 5–10. Repeated cells in the body, over any starting point:

| Course | 32 cells | 64 cells | 96 cells |
|---|---:|---:|---:|
| `interior` | 0–7 | 16–23 | 48 |
| `wrap` | 1–2 | 14–15 | 26–28 |

- [x] **Step 2: Write `MdasBoardTest`.** Draw `GameBoard` at 328 × 428 dp with 12 × 16 cells, which gives 25 dp cells as on a 360 dp phone. Pass `classicRunning = true`. Pick the renderer with an intent, as `ClassicRendererExperimentTest.saveMatchedStills` does. Copy the screen with `PixelCopy` after the frame commits, because long snakes can time out `captureToImage`. Skip mesh cases below API 29.

| Test | Assertions |
|---|---|
| `coursesAreLegalAndCrossThemselves` | Neighboring cells are one move apart. No move reverses. Repeated cells match the table above. |
| `ordinaryLaunchDrawsTheMeshWithCulledCopies` | A launch with no extras except `MESH_WORK_EXTRA`. At 96 cells on both courses `effectiveMode` is `canvas_mesh` and `culled == shadows + bases`. |
| `crossingSnakeHasNoHoles` | Both renderers, both courses, 96 cells, phases 0, 0.5 and 0.9. At every body cell center on the board, green is above 0.35 and above red. Use no apples. Skip the first three and last three cells, because both ends move. |
| `labelLooksTheSameOnAndOffTheBody` | Both renderers. Labels A, B and C. Draw the same apple in the same cell with and without a body under it. Inside the center 0.5 × 0.35 of the cell, no channel differs by more than 8 levels. |
| `labelsAreLargeAndStayInsideTheApple` | Cream ink of `A`, `B` and `C` is at least 9.5 dp tall and at most 0.8 of a cell wide. |
| `boardUsesTheGivenDescription` | `description = "Answers"` is announced. Without it, `Snake game board`. |
| `saveCrossingStills` | Runs only with `-e t027Stills true`. Saves PNG files to `files/t027/stills`. |

  Stills, each in both renderers: `interior96`, `wrap96`, `cross12` (one right-angle crossing), `tail-1` to `tail-4` (the same snake at phases 0.1 and 0.9 of two moves while its tail leaves the crossing), `labels` (A, B and C on the body) and `classic-apple` (no number).

- [x] **Step 3: Compile, run and confirm the failures.** First fail on the missing `description` parameter. Add only the parameter. Then `labelsAreLargeAndStayInsideTheApple` must fail, because labels are about 6 dp tall today. Save the `classic-apple` stills now as the "before" pictures. Class list: `com.acp.snakemath.core.ui.drawing.MdasBoardTest`.
- [x] **Step 4: Enlarge labelled apples.** In `AppleDrawing.draw`, when `label != null`, scale the canvas by 1.15 after moving to the cell center. Use a text size of 30 and a width limit of 34. Name the three values. Leave the path for apples without a label as it is. Rerun. Then save the stills:

```powershell
& $adb -s emulator-5554 shell am instrument -w -e t027Stills true -e class com.acp.snakemath.core.ui.drawing.MdasBoardTest#saveCrossingStills com.acp.snakemath.test/androidx.test.runner.AndroidJUnitRunner
```

  Copy them out with `adb exec-out run-as com.acp.snakemath cat files/t027/stills/<name>.png` in Git Bash. PowerShell damages binary output. The `classic-apple` files must match the "before" files byte for byte (`cmp`).

- [x] **Step 5: Judge the pictures.** Open each one. Record a yes or no for each line in the evidence README:
  1. The body has no gap, hole or missing piece.
  2. The head is above everything.
  3. Every letter is easy to read, on and off the body.
  4. In the mesh, does the crossing flip between `tail-1` and `tail-4`?

  Lines 1 to 3 must be yes in both renderers. If not, stop and report. If line 4 is yes, make the one allowed fix: in `ClassicMeshDrawing.body`, draw the `tail` buffer before `middle`. Retake the stills. If the flip remains, undo the fix, record it and continue. The mixed color bands in the slower renderer and spots showing through are expected.

- [x] **Step 6: Check Classic drawing.** Run `com.acp.snakemath.core.ui.drawing.GameBoardTest`, `com.acp.snakemath.core.ui.drawing.ClassicMeshBoardTest` and `com.acp.snakemath.core.ui.drawing.PreparedSnakeHeadTest`. Expected: pass, except ISS-029 at 5,466 pixels. After a mesh fix, also build and run the pacing board tests. Expected: 4 pass.

```powershell
.\gradlew.bat -PsmPacing=true :app:assemblePacing :app:assemblePacingAndroidTest --console=plain
& $adb -s emulator-5554 install -r app\build\outputs\apk\pacing\app-pacing.apk
& $adb -s emulator-5554 install -r -t app\build\outputs\apk\androidTest\pacing\app-pacing-androidTest.apk
& $adb -s emulator-5554 shell am instrument -w -e class com.acp.snakemath.core.ui.drawing.PacingBoardTest com.acp.snakemath.pacing.test/androidx.test.runner.AndroidJUnitRunner
```

- [x] **Step 7: Verify and report.** Run `.\gradlew.bat :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:lintDebug --console=plain`. Expected: success and 0 lint errors. Report the pictures to the controller first. The controller looks at them before Task 3 starts.

### Task 2: One owner for both modes

Delivers a `GameViewModel` that can run an MDAS round. The app still shows the placeholder.

**Files:**
- Create: `<main>/core/model/RoundState.kt`, `<main>/feature/game/RoundRules.kt`
- Modify: `<main>/core/model/ClassicState.kt`, `<main>/core/model/MdasState.kt` (implement `RoundState`, nothing else)
- Modify: `<main>/feature/game/GameUiState.kt`, `<main>/feature/game/GameViewModel.kt`
- Test: create `<test>/feature/game/MdasGameViewModelTest.kt`, `<testDebug>/feature/game/MdasTraceTest.kt`
- Test: modify `<testDebug>/core/ui/drawing/ClassicTraceFactsTest.kt` (`classic =` becomes `round =` in `GameUiState.copy` calls only)

**Interfaces:**
- Consumes: both engines, both configs, `BestScoreRepository`, `RenderHistoryReducer`.
- Produces:

```kotlin
// core/model/RoundState.kt
/** What the owner and board need from a round in either mode. */
sealed interface RoundState {
    val board: BoardSize
    val snake: List<GridPoint>
    val direction: Direction
    val plannedMove: PlannedMove?
    val score: Int
}

// feature/game/RoundRules.kt
internal interface RoundRules {
    val mode: GameMode
    fun create(): RoundState
    /** Returns the same instance when the turn is rejected. */
    fun turn(round: RoundState, direction: Direction): RoundState
    fun tick(round: RoundState, activeMillis: Long): RoundState
    fun grassSeed(): Long? = null
}
internal class ClassicRules(config: ClassicConfig, chooseIndex: (Int) -> Int, enableCrickets: Boolean = false,
    chooseCricket: (Int) -> Int = { 0 }, chooseHop: (Int) -> Int = { 0 },
    nextGrassSeed: () -> Long = { 0L }) : RoundRules
internal class MdasRules(config: MdasConfig, chooseMath: (Int) -> Int, chooseCell: (Int) -> Int) : RoundRules
/** READY, RUNNING, GAME_OVER or COMPLETED. Never PAUSED, which belongs to the owner. */
internal fun RoundState.phase(): GamePhase

// GameUiState: `round: RoundState` replaces `classic` in the same constructor position
val classic: ClassicState get() = round as ClassicState
val mdas: MdasState get() = round as MdasState

// GameViewModel
class GameViewModel internal constructor(private val rules: RoundRules, private val nowMillis: () -> Long,
    private val tickMillis: Long = 240L, private val bestScores: BestScoreRepository? = null) : ViewModel()
// Both existing Classic constructors keep their parameters, names and defaults, and build ClassicRules.
constructor(config: MdasConfig, nowMillis: () -> Long, chooseMath: (Int) -> Int, chooseCell: (Int) -> Int,
    tickMillis: Long = 240L, bestScores: BestScoreRepository? = null)
```

- [x] **Step 1: Record the baseline.** Run the command in Step 5 without the new classes. Note the test counts.
- [x] **Step 2: Write `MdasGameViewModelTest`** with `MainDispatcherRule` and the clock pattern of `GameViewModelTest`. Prepared rounds use this helper:

```kotlin
private fun rules(ahead: Int = 11, lives: Int = 5): RoundRules {
    val config = MdasConfig.phone(MdasDifficulty.HARD)
    val cells = listOf(GridPoint(8, 8), GridPoint(0, 0), GridPoint(0, 1))
    val round = MdasEngine.create(config, { 0 }, { 0 }).copy(
        question = MathQuestion(MathExpression(listOf(5, 3, 2), listOf(MathOperator.ADD, MathOperator.MULTIPLY)),
            11, listOf(16, 11, 13)),
        answers = listOf(11, 16, 13).sortedByDescending { it == ahead }
            .zip(cells) { value, cell -> AnswerApple(value, cell) },
        lives = lives)
    return object : RoundRules by MdasRules(config, { 0 }, { 0 }) {
        override fun create(): RoundState = round
    }
}
```

  The head starts at (7,8) moving right, so apple `ahead` is eaten on the first move.

| Test | Assertions |
|---|---|
| `readyWaitsForTheFirstSwipe` | Phone and tablet, all levels, through the public MDAS constructor. READY, 5 lives, `best` null, `grassSeed` null. LEFT is ignored. After RIGHT the head moves at 240 ms, not at 239. |
| `correctAnswerPublishesOnce` | Collect every state. At 240 ms exactly one new state: score 10, 4 cells, question 2, three new apples, a new interval and history one step longer. |
| `wrongAnswerKeepsPlaying` | `ahead = 16`. 4 lives, 3 cells, score 0, RUNNING, `lastAnswer.chosenValue` 16. The next move commits 240 ms later. |
| `finalWrongAnswerIsCommitted` | `ahead = 16, lives = 1`. GAME_OVER with the head at (8,8), history one step longer and no plan. `buildSnakeGeometry(before, 1f)` and `(after, 1f)` have the same head point and angle. After 1,000 ms nothing changed. |
| `pauseAndBackgroundKeepTheRound` | Pause at 90 ms. Same `mdas` and `history` instances, fraction 0.375. Losing and regaining the foreground stays PAUSED. Resume commits 150 ms later. |
| `pauseBeforeTheFirstSwipeReturnsToReady` | Pause, resume, READY, no clock. |
| `restartKeepsTheLevel` | From RUNNING and from GAME_OVER: new session id, HARD, 5 lives, score 0, `lastAnswer` null. A turn with the old id does nothing. |
| `leavingStopsTheRound` | After `leave`, time and turns change nothing. |
| `mdasBestIsSavedSeparately` | `Ready(BestScores(classic = 500, mdas = 0))`: after a correct answer the submissions are `[MDAS to 10]` and `best` is 10. With `mdas = 40`, `best` is 40. |

- [x] **Step 3: Write `MdasTraceTest`.** Set `ClassicTrace.swipeOutcomeObserver`, then run an accepted turn, a rejected turn and a turn while paused inside `ClassicTrace.swipe(null, sessionId, direction) { ... }` on an MDAS owner. Assert no crash and no observed outcome. Clear the observer afterwards.
- [x] **Step 4: Run and confirm it fails** on the missing `RoundRules`, `MdasRules` and constructor.
- [x] **Step 5: Implement.**
  - Keep the loop's order of work: compute the plan and active time, tick, commit history, read the clock again, publish once, trace, then submit a raised score.
  - Replace `ClassicEngine` calls with `rules`, status checks with `phase()`, and `GameMode.CLASSIC` in the best-score code with `rules.mode`. The saved best is `classic` or `mdas` by mode.
  - Put every `ClassicTrace` call behind one check that the mode is `CLASSIC`.
  - Rerun. Expected: the baseline tests and all new tests pass.

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "*GameViewModelTest" --tests "*MdasTraceTest" --tests "*ClassicTraceFactsTest" --tests "*Classic*Test" --console=plain
```

- [x] **Step 6: Check Classic on the emulator.** Build and install. Run `com.acp.snakemath.feature.classic.ClassicGameLifecycleTest`, `com.acp.snakemath.feature.classic.ClassicGameScreenTest`, `com.acp.snakemath.feature.classic.ClassicCricketScreenTest`, `com.acp.snakemath.feature.classic.ClassicGestureTest` and `com.acp.snakemath.feature.classic.ClassicBestScoreTest`. Expected: pass without edits.
- [x] **Step 7: Verify and report.** Run Task 1 Step 7's command. Then run `.\gradlew.bat -PsmPacing=true :app:testPacingUnitTest --console=plain`. Expected: success.

### Task 3: The MDAS screen (M6.1, M6.4, M6.5, M6.6)

Delivers the full screen for any given state, tested with fixtures. The app still shows the placeholder.

**Files:**
- Create: `<main>/feature/game/GameScreenParts.kt`, `<main>/feature/game/GameRoute.kt`
- Create: `<main>/core/ui/components/MathText.kt`, `<main>/core/ui/components/QuestionCard.kt`, `<main>/core/ui/components/LivesPill.kt`
- Create: `<main>/feature/mdas/MdasGameScreen.kt`, `<main>/feature/mdas/MdasGameRoute.kt`, `<main>/feature/results/MdasResultsOverlay.kt`
- Modify: `<main>/feature/classic/ClassicGameScreen.kt`, `<main>/feature/game/ClassicGameRoute.kt`
- Modify: `<main>/core/ui/theme/Color.kt`, `Dimens.kt`, `Type.kt`, `app/src/main/res/values/strings.xml`
- Test: create `<androidTest>/feature/mdas/MdasFixtures.kt`, `MdasGameScreenTest.kt`, `MdasGameLayoutTest.kt`

**Interfaces:**
- Consumes: Task 1's larger labels and `description`. Task 2's `GameUiState.mdas` and `GameViewModel`.
- Produces:

```kotlin
// GameScreenParts.kt: moved out of ClassicGameScreen.kt without changes to their look
@Composable internal fun GameHeader(score: Int, best: Int?, logo: Boolean, onPause: () -> Unit)
@Composable internal fun GameOverlayHost(sessionId: Long, content: @Composable () -> Unit)  // scrim, touch blocker, centering

// GameRoute.kt: the body of today's ClassicGameRoute
internal class GameActions(val onTurn: (Direction) -> Unit, val onPause: () -> Unit, val onResume: () -> Unit,
    val onRestart: () -> Unit, val onHome: () -> Unit)
@Composable internal fun GameRoute(viewModel: GameViewModel, onHome: () -> Unit, isCurrent: () -> Boolean,
    screen: @Composable (state: GameUiState, fraction: () -> Float, actions: GameActions) -> Unit)
// ClassicGameRoute keeps its signature and calls GameRoute.
@Composable fun MdasGameRoute(viewModel: GameViewModel, onHome: () -> Unit, isCurrent: () -> Boolean,
    modifier: Modifier = Modifier)

// MathText.kt
@Composable internal fun MathExpression.text(): String     // "5 + 3 × 2"
@Composable internal fun MathExpression.spoken(): String   // "5 plus 3 times 2"

/** The letter for an answer is its position in question.options. Used by the card and the apples. */
internal fun MathQuestion.letterOf(value: Int): String     // "A", "B" or "C"; in MathText.kt

@Composable internal fun QuestionCard(question: MathQuestion, number: Int, compact: Boolean,
    modifier: Modifier = Modifier, header: @Composable () -> Unit)
@Composable internal fun LivesPill(lives: Int, total: Int, compact: Boolean, modifier: Modifier = Modifier)
@Composable fun MdasGameScreen(state: GameUiState, fraction: () -> Float, onTurn: (Direction) -> Unit,
    onPause: () -> Unit, onResume: () -> Unit, onRestart: () -> Unit, onHome: () -> Unit,
    modifier: Modifier = Modifier)
@Composable fun MdasResultsOverlay(score: Int, best: Int?, difficulty: MdasDifficulty,
    lastAnswer: AnsweredQuestion?, onRetry: () -> Unit, onHome: () -> Unit, modifier: Modifier = Modifier)

// androidTest MdasFixtures.kt
internal fun mdasFixture(phase: GamePhase = GamePhase.READY, tablet: Boolean = false, score: Int = 0,
    lives: Int = 5, expression: MathExpression = MIXED, answered: AnsweredQuestion? = null,
    best: Int? = null): GameUiState
```

**Layout:**

| Part | Phone, full | Phone, compact | Tablet rail |
|---|---|---|---|
| Used when | height above 620 dp and font scale below 1.3 | otherwise | width at least 700 dp and wider than tall |
| Top | `GameHeader`, logo from 360 dp wide | `GameHeader`, no logo | Left column, 264 dp: logo, header, label, hearts, card |
| Next row | "MDAS LEARNING" label and hearts | none | |
| Question card | "FIND THE ANSWER", expression 56 dp high | hearts, expression 48 dp high | as phone, full |
| Choices, inside the card | one row `A 16   B 11   C 13`, 32 dp high | same, 26 dp high | as phone, full |
| Middle | board fills the rest | same | board on the right |
| Under the board | message line | same | same |

Sizes are measured inside the safe area and the 16 dp gutters, as Classic does.

- [x] **Step 1: Move the shared parts.** Record the Classic layout, screen and lifecycle results first. Extract `GameHeader`, `GameOverlayHost` and `GameRoute`. Rerun the same tests unedited. Expected: the same results. Classes: `com.acp.snakemath.feature.classic.ClassicGameLayoutTest,com.acp.snakemath.feature.classic.ClassicGameScreenTest,com.acp.snakemath.feature.classic.ClassicGameLifecycleTest`.
- [x] **Step 2: Write `MdasFixtures` and `MdasGameScreenTest`.** `MIXED` is `5 + 3 × 2` with options 16, 11 and 13. Build states with `MdasEngine.create(...).copy(...)`. For GAME_OVER, tick a one-life round onto apple 16.

| Test | Assertions |
|---|---|
| `lettersMatchTheChoices` | For the options 16, 11, 13 and 144, 9, 100: the card shows them in that order as A, B, C, and each apple passed to the board has the letter of its own value. After the apple with B is eaten, the other two keep A and C. |
| `readyShowsEverything` | `5 + 3 × 2 = ?`, the three choices, `FIND THE ANSWER`, `MDAS LEARNING`, `SWIPE TO MOVE`, Pause, `5 of 5 lives left`, `Best, unavailable`. Not shown: `CLASSIC APPLE`. |
| `questionAndAnswersAreSpoken` | `Question 1. What is 5 plus 3 times 2?` in a polite live region. The choices read `A, 16`, `B, 11` and `C, 13`. Board: `Snake game board. Answer apples A, B and C`. The other operators read "minus" and "divided by". |
| `correctFeedbackShowsTheSolvedQuestion` | `Correct! 8 + 5 = 13`, polite live region, spoken `Correct. 8 plus 5 equals 13`. The new question is visible at the same time. |
| `wrongFeedbackShowsTheRightAnswer` | `Not quite. 5 + 3 × 2 = 11`, while RUNNING and with no overlay. `4 of 5 lives left`. |
| `feedbackStaysWhilePausedAndClearsOnRestart` | The same message before and after a pause. A fixture without a last answer shows the swipe hint in READY and a blank line in RUNNING. |
| `pauseHidesTheBoardFromTalkBack` | RESUME, RESTART and HOME each call back once. The question, board and Pause have no semantics. |
| `resultsExplainTheLastMistake` | `GAME OVER`, `MDAS LEARNING · Hard`, the final score, `Best score, 120`, `5 + 3 × 2 = 11`, `You picked 16`. TRY AGAIN and HOME call back once. |
| `boardUsesTheFastRenderer` | With an intent carrying only `MESH_WORK_EXTRA`: `canvas_mesh` with culled copies. With `reference` and a run ID: `reference`. API 29 and newer. |
| `swipesTurnAndNothingElseDoes` | A swipe on `mdas_board` calls `onTurn` once. No node is an arrow button. A swipe while paused calls nothing. |

- [x] **Step 3: Write `MdasGameLayoutTest`** in the style of `ClassicGameLayoutTest`. Use text scales 1, 1.3 and 2.

| Viewport (dp) | Board | Smallest allowed cell |
|---|---|---:|
| 320 × 504 | 12 × 16 | fits only. Record the size. |
| 360 × 568 | 12 × 16 | 18 dp at scale 1. Record the others. |
| 360 × 728 | 12 × 16 | 18 dp |
| 390 × 780 | 12 × 16 | 18 dp |
| 1024 × 704 | 20 × 16 | 18 dp |
| 360 × 576 | 20 × 16 | fits only. Record the size. |

  - `everythingFits`: use the widest texts, `19 + 81 ÷ 9 = ?`, choices `144`, `132` and `120`, and `Not quite. 19 + 81 ÷ 9 = 28`. Everything is inside the viewport and nothing overlaps. Text is not cut. Cells are square. Pause is at least 48 dp. The expression's text layout is at least 35 dp tall.
  - `scoresFit`: score 550 with best 990 everywhere. Score 1890 with best 3170 everywhere except 320 × 504 at scale 2. Record that case.
  - `boardNeverMoves`: at every size and scale, `mdas_board` has identical bounds for READY, each message, `8 + 5`, `19 + 81 ÷ 9`, choices from one to three digits, 5 to 0 lives, and scores 0 and 1890.
  - `overlaysScrollAtLargeText`: 320 × 440 at scale 2. Every action can be reached and is at least 48 dp tall, for pause and results.

- [x] **Step 4: Compile the device tests and confirm they fail** on the missing screen.
- [x] **Step 5: Implement.**
  - **Colors:** `questionCard` `#023814`, `heart` `#F9453E`, `heartLost` cream at 55%. Draw hearts with one cached path: filled for a life, a 2 dp outline for a lost one.
  - **Text:** `mathExpression` is the display font at 50 sp with a line height of `1.1.em`. A fixed `sp` line height would stop autosizing from working. Draw it with `BasicText(maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(16.sp, 50.sp, 1.sp))`, centered in a box of the fixed height above. The card has 12 dp side padding and 8 dp above and below. The box height must not depend on the text.
  - **Choices:** three equal columns on one line, letter in gold and number in cream, in the display font. Up to 24 sp, shrinking to fit the fixed row height. No apple pictures and no tap action: the answer is chosen by steering.
  - **Hearts:** 26 dp in a 40 dp pill. In compact, 20 dp in a 24 dp row.
  - **Message line:** use `label` style with the same `minLines` and `maxLines`: 1 below font scale 1.4, otherwise 2. Gold for correct, cream for wrong and for the hint. Show the last answer in every phase. Without one, show the hint in READY and keep a blank line otherwise.
  - **Board:** build the pose with `SnakeRenderPose(state.history, mdas.direction, mdas.plannedMove, state.firstInterval)` and `RenderApple(cell, question.letterOf(value))`. Remember both with the same inputs as `ClassicBoard`. Pass `classicRunning` as Classic does, the test tag `mdas_board` and the spoken answers. Pass no grass. Add one comment on `GameBoard`'s `classicRunning`: "Not null for a live round in either mode."
  - **Recomposition:** give each part only the values it shows, so a plain move redraws the board and not the question.
  - **Results:** order is title, mode and level, final score, best, solved question, picked number, TRY AGAIN, HOME.
- [x] **Step 6: Run the device tests.** Expected: PASS. If `assertTextFits` cannot read autosized text, check `hasVisualOverflow` on its layout result and say so. Classes: `com.acp.snakemath.feature.mdas.MdasGameScreenTest,com.acp.snakemath.feature.mdas.MdasGameLayoutTest`, then Step 1's Classic list.
- [x] **Step 7: Save pictures.** Add an opt-in test to `MdasGameScreenTest`, enabled by `t027Stills`. Save READY, wrong feedback, results, 360 × 568 at scale 1, 360 × 728 at scale 2 and the tablet rail. Copy them to `docs/verification/T-027/stills/`. Compare with the mockup and list the differences.
- [x] **Step 8: Verify and report.** Run Task 1 Step 7's command. Expected: success and 0 lint errors.

### Task 4: Connect MDAS to the app

Delivers playable MDAS from Home, with a saved best score.

**Files:**
- Modify: `<main>/app/navigation/SnakeMathNavHost.kt` (the MDAS branch of `composable<Game>`), `app/src/main/res/values/strings.xml`
- Delete: `<main>/feature/game/GameEntryScreen.kt` and the string `gameplay_unavailable`
- Test: create `<androidTest>/feature/mdas/MdasGameLifecycleTest.kt`, `<androidTest>/app/navigation/MdasNavigationTest.kt`
- Test: modify `<androidTest>/app/navigation/ModeEntryNavigationTest.kt`, `<androidTest>/app/navigation/NavigationRecreationTest.kt`, `<androidTest>/feature/modes/ModesLayoutTest.kt`

**Interfaces:**
- Consumes: `MdasGameRoute`, the MDAS constructor of `GameViewModel`, the `bestScores` parameter of `SnakeMathNavHost`, `FakeBestScoreRepository`.
- Produces: no new API.

- [x] **Step 1: Write `MdasNavigationTest`,** hosting `SnakeMathNavHost` with a fake at `Ready(BestScores(classic = 20, mdas = 30))`.

| Test | Assertions |
|---|---|
| `everyLevelStartsItsOwnRound` | For each level: PLAY opens a READY round. The entry's `GameViewModel` has that level and the board for this device. |
| `backPausesThenHomeLeaves` | Back shows PAUSED. Back again stays there. HOME opens Home with one Home entry and no Game entry. The next MDAS visit starts at Easy. |
| `mdasBestReachesHeaderAndHome` | The header shows `Best, 30`. Submit `MDAS, 40` to the fake. The header shows 40. After leaving, Home shows `MDAS best, 40` and `Classic best, 20`. |
| `experimentLaunchDoesNotSaveMdas` | Inside `WithClassicRendererExperiment` with a run ID, the header shows `Best, unavailable`. |

- [x] **Step 2: Write `MdasGameLifecycleTest`** with a controlled clock, as `ClassicGameLifecycleTest.host` does, and rounds prepared as in Task 2.
  - `backgroundFreezesUntilResume` and `recreationKeepsTheRound`: same `mdas` and `history` instances, PAUSED, fraction 0.375.
  - `realSwipeAnswersAQuestion`: swipe right on the board, advance 240 ms. The score is 10, `Correct! 5 + 3 × 2 = 11` shows and the snake is still RUNNING.
  - `lastMistakeShowsResultsAndRetryKeepsTheLevel`: one life, apple 16 ahead. At 240 ms results show. The head is on the apple's cell. TRY AGAIN gives READY, Hard, 5 lives and score 0.
  - `backFromResultsGoesHomeOnce`.
- [x] **Step 3: Update the old tests to [DD-047](../decisions/DD-047-mdas-round-lifecycle.md).** Change only the steps that used the MDAS placeholder.
  - `ModeEntryNavigationTest`: six tests leave the placeholder with Back, `Back to modes` or `Home`. They now use Back, PAUSED and HOME. Keep the stale-callback checks, using the pause card's actions. Move the "level is kept" check to Difficulty → Modes → Difficulty.
  - `NavigationRecreationTest`: the MDAS case expects PAUSED and Hard on the owner after recreation.
  - `ModesLayoutTest`: remove `placeholdersFitAllSizeAndFontProfiles`.
- [x] **Step 4: Build, install, run and confirm the failures** on the placeholder.
- [x] **Step 5: Implement the MDAS branch.** Choose `MdasConfig.tablet` or `phone` with the same 600 dp check as Classic. Create the owner with two separate `Random(Random.nextLong())` sources. Pass `bestScores` only when `classicRendererSession(true).runId` is null. Delete the placeholder.
- [x] **Step 6: Run the device tests** in three commands. Expected: PASS, except tests that skip themselves by design.

```text
1  com.acp.snakemath.feature.mdas.MdasGameLifecycleTest,com.acp.snakemath.app.navigation.MdasNavigationTest,com.acp.snakemath.feature.mdas.MdasGameScreenTest
2  com.acp.snakemath.app.navigation.ModeEntryNavigationTest,com.acp.snakemath.app.navigation.NavigationRecreationTest,com.acp.snakemath.app.navigation.BestScoreNavigationTest,com.acp.snakemath.app.navigation.SnakeMathNavigationTest
3  com.acp.snakemath.feature.modes.ModesLayoutTest,com.acp.snakemath.feature.modes.ModesScreenTest,com.acp.snakemath.feature.classic.ClassicGameLifecycleTest,com.acp.snakemath.feature.classic.ClassicBestScoreTest
```

- [x] **Step 7: Verify.** Run Task 1 Step 7's command. Expected: success and 0 lint errors.
- [x] **Step 8: Play the installed debug app** with real swipes. Use `adb shell input swipe`, reading the board from screenshots.
  1. Home → PLAY → MDAS → Easy → PLAY. Give one correct and one wrong answer. Save a screenshot of each message.
  2. Pause with Back. Press the Home key, return, and check it is still paused. Resume.
  3. During the round run `adb -s emulator-5554 shell am force-stop com.acp.snakemath`. Reopen. Home shows the MDAS score.
  4. Play Hard to game over. Check the card. TRY AGAIN keeps Hard.
  5. Play one Classic round and check it looks the same.

  Record results in `docs/verification/T-027/README.md`. Say which steps could not be done.

### Task 5: Time long snakes and run the full checks

Delivers evidence that MDAS stays smooth in the pacing build, and the final report.

**Files:**
- Create: `<androidTest>/feature/mdas/MdasLengthPlaybackTest.kt`, `<androidTest>/testutil/PlaybackFrames.kt`
- Modify: `<androidTest>/feature/classic/ClassicLengthPlaybackTest.kt` (move out the shared frame counter and intent helper only)
- Modify: `docs/verification/T-024/measure.sh` (two optional settings)
- Evidence: `docs/verification/T-027/README.md`, `docs/verification/T-027/receipts/`

**Interfaces:**
- Consumes: `crossingCourse` and `crossingSnake` from Task 1, `RoundRules` and `MdasRules` from Task 2, `MdasGameRoute` from Task 3.
- Produces: `MdasLengthPlaybackTest#playAtFixedLength`, with the same arguments, log tag and log lines as the Classic fixture.

- [x] **Step 1: Write the fixture.** Follow `ClassicLengthPlaybackTest`. Move `FrameFacts` and `rendererIntent` to `PlaybackFrames.kt` as internal, and use them from both. Differences:
  - `ClassicConfig` rejects a start that crosses itself. Create a normal Hard round, then `copy` in `crossingSnake(...)`, its heading and apples from `AnswerPlacer.place`. Return it from `create()` as in Task 2's helper. Play it through the internal `GameViewModel` constructor.
  - Steer one move ahead along `crossingCourse`. Use fixed seeds, `Random(9)` for questions and `Random(10)` for cells.
  - The snake may eat apples. Log the final length, score and lives. If a seed loses all lives before the end, choose another seed for every run and record it.
  - Assert: every move is on the course, RUNNING at the end, the expected renderer, and, where Task 1's table lists that length, its number of repeated cells in the starting body. Interior crosses no edge. Wrap crosses both kinds. Keep the messages `No crossing of a side edge` and `No crossing of the top or bottom edge`, because the script looks for them.
- [x] **Step 2: Extend `measure.sh`.** With no settings it must behave as before.
  - `fixture=${FIXTURE:-com.acp.snakemath.feature.classic.ClassicLengthPlaybackTest#playAtFixedLength}`, used in the `am instrument` line.
  - `receipts=${RECEIPTS:-$here/receipts}`, used for the CSV file and the `raw` folder.
  - Mention both in the usage comment. Check with `bash -n`, then run the parser check from the T-024 README. It must print nothing.
- [x] **Step 3: Build and install the pacing pair** with the four commands in Task 1 Step 6, leaving out the test run. Record both APK checksums. Try one run and check that the renderer line says `effective=canvas_mesh scene=null culled=all`.
- [ ] **Step 4: Time it.** No build running, emulator awake. Note free memory and open programs. In Git Bash, at most five runs per command:

```bash
export FIXTURE=com.acp.snakemath.feature.mdas.MdasLengthPlaybackTest#playAtFixedLength
export RECEIPTS="$PWD/docs/verification/T-027/receipts" CSV=mdas.csv
for course in interior wrap; do for cells in 32 64; do bash docs/verification/T-024/measure.sh pacing default $course $cells 1; done; done
```

| Runs | Must pass? |
|---|---|
| `default`, both courses, 32, 64 and 96 cells, 2 repeats (12 runs) | Yes |
| `default`, interior, 3 cells, 2 repeats | Yes |
| `default`, both courses, 192 cells, 1 run each | No. Shows what happens beyond the target. |
| `reference`, both courses, 32 cells, 1 run each | No. Shows what release players would see. |

  **Limits for each required run:** at least 30 fps, at most 1% of gaps over 100 ms, none over 250 ms. So the `result` column must be `pass` or `fail:moves`. Report the move count, but it is not a limit here. It is a known issue in both modes.

  Replace a run only if another program clearly disturbed it, and keep the old row. If a required run misses a limit twice, save one `dumpsys gfxinfo com.acp.snakemath.pacing framestats` dump for that case. Stop and report. Do not tune the renderer in this task.

- [ ] **Step 5: Time the build Dev plays.** Install the debug pair. Run `measure.sh debug default` once for each course at 96 cells. Report the figures without a limit.
- [ ] **Step 6: Run the full checks.**

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:assembleRelease :app:testDebugUnitTest :app:lintDebug --console=plain
.\gradlew.bat -PsmPacing=true :app:assemblePacing :app:assemblePacingAndroidTest :app:testPacingUnitTest --console=plain
```

  Reinstall the debug pair. Run the phone suite in eight commands, replacing `-e class <classes>` with `-e numShards 8 -e shardIndex 0` through `7`. Expected: only the known failures. Rerun an ISS-030 timeout alone once.

- [x] **Step 7: Report.** Fill in `docs/verification/T-027/README.md`: timing table, conditions, stills, layout sizes, skips and failures. Add an **Implementation report** under Steps here: base revision, changed files, red and green results, models used and open points. Leave the final debug app installed for Dev. The controller then reviews the whole diff, reruns checks and writes the worklog.

### Implementation report

**Status (2026-12-24):** Tasks 1 to 4 done. Task 5 is **stopped at a missed pacing limit**: at 96 cells on the crossing wrap course MDAS drew 15.4 and 14.6 fps, with 2.8% and 2.7% of gaps over 100 ms. The limits are 30 fps and 1%. Evidence for all tasks: [docs/verification/T-027](../verification/T-027/README.md).

**Base and state:** branch `feature/m6-mdas-gameplay`. T-027 started from `0607422`; Tasks 1 and 2 are in `86446d7`, Tasks 3 and 4 in `499117b`. Task 5 is uncommitted on `499117b`.

**Changed files**

- Task 1: `AppleDrawing.kt`, `GameBoard.kt`, `GameDrawingTokens.kt`, debug `ClassicMeshDrawing.kt` (tail buffer drawn first); tests `CrossingCourses.kt`, `MdasBoardTest.kt`.
- Task 2: `RoundState.kt`, `RoundRules.kt`, `ClassicState.kt`, `MdasState.kt`, `GameUiState.kt`, `GameViewModel.kt`; tests `MdasGameViewModelTest.kt`, `MdasTraceTest.kt`, `ClassicTraceFactsTest.kt` and `ClassicGameLayoutTest.kt` (the field rename).
- Task 3: `GameScreenParts.kt`, `GameRoute.kt`, `ClassicGameRoute.kt`, `ClassicGameScreen.kt`, `MathText.kt`, `QuestionCard.kt`, `LivesPill.kt`, `LineBox.kt`, `MdasGameScreen.kt`, `MdasGameRoute.kt`, `MdasResultsOverlay.kt`, theme `Color.kt`, `Dimens.kt`, `Type.kt`, `strings.xml`; tests `MdasFixtures.kt`, `MdasGameScreenTest.kt`, `MdasGameLayoutTest.kt`.
- Task 4: `SnakeMathNavHost.kt`, `strings.xml`, `GameEntryScreen.kt` removed; tests `MdasGameLifecycleTest.kt`, `MdasNavigationTest.kt`, `ModeEntryNavigationTest.kt`, `NavigationRecreationTest.kt`, `ModesLayoutTest.kt`.
- Task 5: tests `MdasLengthPlaybackTest.kt`, `testutil/PlaybackFrames.kt`, `ClassicLengthPlaybackTest.kt` (moved code only); `docs/verification/T-024/measure.sh` (`FIXTURE`, `RECEIPTS`); `docs/verification/T-027/`.

**Red, then green:** Tasks 1, 3 and 4 are tabled in the evidence README. It has no record for Task 2. Task 5 adds measurement code only.

**Models:** Tasks 1 to 4: Sonnet 5.6, two earlier sessions. Task 5: Sonnet 5.6 (`claude-sonnet-5-6`), one session. A code reviewer ran beside Task 5; its model is not recorded here.

**Release still uses the slower renderer.** Only the debug and pacing builds draw with the mesh. No MDAS timing of the slower renderer was taken.

**Open points**

1. The pacing limits are missed on the wrap course (32 cells: 29.4 fps, one run; 64: 18.5 fps, one run; 96: both runs). The render thread is the bottleneck (58.5 ms median draw-command issue). The definition-of-done line on the 14 pacing runs is not met.
2. Five required runs, the four runs without a limit and Step 5 (debug build) were not run.
3. No Classic control was run, so the share caused by MDAS itself is unknown.
4. Moves reached 70.4% to 91.2% of the 240 ms schedule (known issue, not a limit).
5. The phone suite in Step 6 is left to the controller.
6. No issue record was written. The long-wrap miss needs one.

## Definition of done

- [x] From Home, a player can start MDAS at each level, answer questions with swipes, reach results and retry at the same level.
- [x] The question, three apples, five hearts, score and best are visible together. The three apples look identical.
- [x] After each answer the solved question is shown while the snake keeps moving. Results show the last missed question and the picked number.
- [x] Back and leaving the app pause the round. Only RESUME continues it. HOME leaves it.
- [x] The MDAS best is saved during play, survives a force-stop and never changes the Classic best.
- [x] The board does not move or resize during a round at any tested size.
- [x] Every listed size fits at text scales 1, 1.3 and 2. Cells are at least 18 dp where the table says so.
- [x] Labels look the same on and off the body. ([DD-052](../decisions/DD-052-letters-on-answer-apples.md) replaced the numbers with letters: about 11 dp tall on a 25 dp cell.)
- [x] Stills of a self-crossing snake in both renderers are saved and show no holes.
- [ ] All 14 required pacing runs meet the three limits and used the mesh with culled copies.
- [x] Classic tests pass, with only the `classic =` to `round =` rename. Builds, unit tests and lint pass. Known failures are listed.
- [x] The report states that release still uses the slower renderer.

**Closed as partial on 2026-12-24.** See the [worklog](../worklog/T-027-2026-12-24.md) and [ISS-031](../issues/ISS-031-long-wrap-frame-rate.md).

## Existing behaviour that must not change

- Classic rules, timing, input, crickets, grass, look, pause and results ([DD-019](../decisions/DD-019-classic-session-lifecycle-and-back.md)).
- Renderer experiment launches: options, run IDs, traces and Classic output.
- The release renderer ([DD-034](../decisions/DD-034-classic-canvas-mesh.md)).
- Difficulty: Easy by default, kept until the player returns Home ([DD-010](../decisions/DD-010-mdas-entry-difficulty.md)). Back from Difficulty goes to Modes.
- A new process starts at Home. Rounds are not saved ([DD-011](../decisions/DD-011-shell-process-restoration.md)).
- An invalid game route returns to Modes.

## Files and lines that matter

Line numbers refer to `9c15360`, before T-025 and T-026. Find the same code again before editing.

- `app/src/main/java/com/acp/snakemath/feature/game/GameViewModel.kt:131-176` — the loop. Its order must stay.
- `app/src/main/java/com/acp/snakemath/feature/game/ClassicGameRoute.kt:14-65` — becomes `GameRoute`
- `app/src/main/java/com/acp/snakemath/feature/classic/ClassicGameScreen.kt:36-133` — layout, overlay and board pattern to follow
- `app/src/main/java/com/acp/snakemath/core/ui/drawing/GameBoard.kt:36-60` — `classicRunning` picks the renderer
- `app/src/main/java/com/acp/snakemath/core/ui/drawing/AppleDrawing.kt:36-54` — number drawing
- `app/src/debug/java/com/acp/snakemath/core/ui/drawing/ClassicRendererExperiment.kt:52-79` — ordinary play uses the mesh with culled copies
- `app/src/debug/java/com/acp/snakemath/core/ui/drawing/ClassicMeshDrawing.kt` — `body`, the drawing order in Task 1 Step 5
- `app/src/main/java/com/acp/snakemath/core/model/ClassicConfig.kt:16` — rejects a self-crossing start
- `app/src/main/java/com/acp/snakemath/app/navigation/SnakeMathNavHost.kt:80-122` — game destination

## Reference

[MDAS mockup](../assets/mockups/mdas-gameplay-v3.png). Match:

- The order: header, mode label and hearts, question card, board, line under the board.
- Cream question text as the largest text on the screen, on a darker card.
- Red hearts, gold scores and red apples with cream numbers.

Differences on purpose: a 12 × 16 board, the approved snake, a plain card and board frame without leaves, no grass or rocks, and no wall-hit rules.

## Out of scope

- Engine, question or scoring changes.
- Switching release to the mesh, or drawing changes beyond Task 1.
- Sound, vibration, heart and apple animations, crickets and grass in MDAS.
- A level button on results, best score per level, automatic difficulty.
- The 240 ms move timing problem.
- Physical phones, real tablets and other emulators.
- Tracker, PRD, architecture and design-system edits, and commits.
