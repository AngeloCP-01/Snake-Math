# T-025 Build the MDAS engine

**Owner:** Dev with Claude · **Created:** 2026-12-23 · **Source:** [P-025](P-025-mdas-engine.md) · [DD-040](../decisions/DD-040-mdas-number-ranges.md) · [DD-041](../decisions/DD-041-mdas-answer-placement.md) · [DD-042](../decisions/DD-042-mdas-separate-engine.md) · Milestone 5, M5.1–M5.7

**Approval:** agreed on 2026-12-23 by Dev in advance, not yet read by Dev. Dev authorized planning, review and subagent implementation without waiting. The controlling session reviews this plan before work starts, then does the independent review, tests and worklog.

**Status:** Done on 2026-12-23. [Worklog](../worklog/T-025-2026-12-23.md)

**Complexity:** Complex. It adds engine rules that M6 depends on. Tasks 1 to 3 are small. Task 4 joins them.

**Execution profile:** Subagent-driven, one implementer and one review per task. Implementers use Sonnet at high effort. The whole-diff reviewer uses Opus at high effort. Record the actual models in the worklog.

**Goal:** A pure Kotlin engine that plays a complete MDAS round.

**Architecture:** `core/math` makes a validated question. `core/game` places three answers and runs the round. `core/model` holds the snapshots that M6 reads.

**Tech stack:** Kotlin and JUnit 4, as already configured.

## Requirement

Given a difficulty and a board, the engine must run a full MDAS round with fair questions, five lives and correct scoring. M6 must be able to show it without changing the engine.

## Global Constraints

- Agents do not commit, stage, push, stash or switch branches. Leave `skills-lock.json` alone.
- Pure Kotlin in `core/model`, `core/game` and `core/math`. No Android, Compose, resources, coroutines or new dependencies.
- Classic behavior stays the same. Do not edit existing Classic tests.
- The only production file edited is `ClassicEngine.kt`, for the shared turn queue in Task 4. All other production files are new.
- All randomness comes from `(Int) -> Int` choosers. The argument is an exclusive upper bound. Reject a result outside it with `require`.
- Follow the numbers in [DD-040](../decisions/DD-040-mdas-number-ranges.md). Keep level limits only in `DifficultyProfile.kt`.
- Both modes wrap at borders. In MDAS only a wrong answer costs a life.
- Do not use an emulator or phone. Do not edit the PRD, `AGENTS.md` or the tracker.
- Write each test first and see it fail for the expected reason.

## Review Focus

- A new wrong apple must never sit in the cell the head is about to enter.
- Growth must follow the body's length, not the number of cells it covers.
- `6 ÷ 2 − 2` must not divide by zero while its wrong-order answer is worked out.
- A chooser that always returns the same number must not hang the question maker.
- The final wrong answer must end the round without making another question.

## Steps

Main files go under `app/src/main/java/com/acp/snakemath/` and tests under `app/src/test/java/com/acp/snakemath/`. Run commands from the repository root.

### Task 1: Questions and evaluation (M5.1, M5.2)

**Files:**
- Create: `core/model/MathExpression.kt`, `core/math/MathEvaluator.kt`, `core/math/DifficultyProfile.kt`, `core/math/ExpressionGenerator.kt`
- Test: `core/math/MathEvaluatorTest.kt`, `core/math/ExpressionGeneratorTest.kt`, `testutil/ScriptedDraws.kt`

**Interfaces:**
- Consumes: `MdasDifficulty`.
- Produces:

```kotlin
// core/model/MathExpression.kt
enum class MathOperator { ADD, SUBTRACT, MULTIPLY, DIVIDE }
/** Unevaluated tokens in reading order. The UI turns operators into symbols and speech. */
data class MathExpression(val operands: List<Int>, val operators: List<MathOperator>)

// core/math/MathEvaluator.kt
internal object MathEvaluator {
    /** Null when any step is negative, fractional or divides by zero. */
    fun evaluate(expression: MathExpression): Int?
    fun apply(left: Int, operator: MathOperator, right: Int): Int?
}

// core/math/DifficultyProfile.kt
internal data class DifficultyProfile(
    val addends: IntRange,
    val subtrahends: IntRange,
    val differences: IntRange,
    val factors: IntRange?,        // null: no × or ÷
    val mixed: MixedRanges?,       // null: one operator only
    val maxNumber: Int,
) { companion object { fun of(difficulty: MdasDifficulty): DifficultyProfile } }
internal data class MixedRanges(val percent: Int, val terms: IntRange, val factors: IntRange)

// core/math/ExpressionGenerator.kt
internal object ExpressionGenerator {
    fun next(profile: DifficultyProfile, chooseIndex: (Int) -> Int): MathExpression
}

// testutil/ScriptedDraws.kt
class ScriptedDraws(vararg values: Int) : (Int) -> Int { fun assertSpent() }
```

`ScriptedDraws` returns its values in order. It fails if a value is outside the bound or if the script runs out.

- [x] **Step 1: Write `MathEvaluatorTest`.** Use a local helper that builds a `MathExpression`.

| Test | Assertions |
|---|---|
| `multipliesAndDividesFirst` | `5 + 3 × 2` = 11, `18 ÷ 3 + 4` = 10, `20 − 2 × 6` = 8 |
| `equalPrecedenceRunsLeftToRight` | `10 − 4 + 3` = 9, `10 − 4 − 3` = 3, `12 ÷ 3 × 2` = 8 |
| `invalidStepsHaveNoAnswer` | null for `7 ÷ 2`, `4 ÷ 0`, `3 − 5` and `2 − 5 + 9` |
| `operandAndOperatorCountsMustMatch` | `IllegalArgumentException` for one operand with no operator, and for two operands with two operators |

- [x] **Step 2: Run and confirm it fails.** Use the Task 1 command below. Expect unresolved `MathExpression` and `MathEvaluator`.
- [x] **Step 3: Implement `MathExpression` and `MathEvaluator`.** Check the counts in `init`. Evaluate in two passes over the tokens: `×` and `÷`, then `+` and `−`.
- [x] **Step 4: Rerun.** Expect the four evaluator tests to pass.
- [x] **Step 5: Write `ExpressionGeneratorTest`.** The draw order in Step 7 makes these scripts exact.

```kotlin
@Test fun scriptedDrawsBuildThePrdExamples() {
    assertDraws(EASY, "8 + 5", 0, 7, 4)
    assertDraws(EASY, "14 - 6", 1, 5, 7)
    assertDraws(MEDIUM, "35 + 12", 0, 25, 2)
    assertDraws(MEDIUM, "6 * 4", 2, 4, 2)
    assertDraws(MEDIUM, "24 / 6", 3, 4, 2)
    assertDraws(HARD, "5 + 3 * 2", 0, 0, 4, 1, 0)
    assertDraws(HARD, "18 / 3 + 4", 0, 6, 1, 4, 3)
    assertDraws(HARD, "12 * 12", 75, 2, 10, 10)
}
```

`assertDraws` is a private helper. It compares a plain-text form of the expression and calls `assertSpent()`. Add these tests:

| Test | Assertions |
|---|---|
| `everyLevelStaysInsideItsLimits` | 20,000 questions per level with `Random(25)`. Evaluation is never null. Answers are 1–20, 1–100 and 1–144. Every operand is between 1 and the same maximum. For two operators, operands and answer are at most 100. |
| `levelsUseOnlyTheirOperators` | In the same run Easy uses exactly `+ −` and Medium and Hard use all four. Easy and Medium always have one operator. Hard has one or two. |
| `hardUsesTwoOperatorsForSeventyFiveOfOneHundredRolls` | Feed each roll 0–99 and return 0 for all later draws. Exactly 75 have two operators. |
| `everyHardShapeAppears` | For shape index 0–10 with later draws 0, the operator pairs match the Step 7 table in order. |

- [x] **Step 6: Run and confirm it fails** on the missing generator.
- [x] **Step 7: Implement `DifficultyProfile` and `ExpressionGenerator`.** Fill the profile from DD-040. `mixed` is `MixedRanges(75, 1..19, 2..9)` for Hard. A range draw is `first + chooseIndex(size)`.

  Draw order: if `mixed` exists, roll 0–99. Below `percent` means two operators. Then draw the kind, then the numbers.

  **One operator.** Choose from the allowed operators in enum order.

| Operator | Draws in order | Expression |
|---|---|---|
| `+` | left, right from `addends` | left + right |
| `−` | b from `subtrahends`, d from `differences` | (b + d) − b |
| `×` | left, right from `factors` | left × right |
| `÷` | b, q from `factors` | (b × q) ÷ b |

  **Two operators.** Choose shape 0–10. `t` means a draw from `terms`, `f` a draw from `factors`.

| # | Shape | Draws in order | First operand and limits |
|---:|---|---|---|
| 0 | a + b × c | a=t, b=f, c=f | |
| 1 | a − b × c | b=f, c=f, r=t | a = b × c + r |
| 2 | a × b + c | a=f, b=f, c=t | |
| 3 | a × b − c | a=f, b=f, c | c from 1 to the smaller of 19 and a × b − 1 |
| 4 | a + b ÷ c | a=t, c=f, q=f | b = c × q |
| 5 | a − b ÷ c | c=f, q=f, r=t | b = c × q, a = q + r |
| 6 | a ÷ b + c | b=f, q=f, c=t | a = b × q |
| 7 | a ÷ b − c | b=f, q=f, c | a = b × q, c from 1 to the smaller of 19 and q − 1 |
| 8 | a − b + c | b=t, d=t, c=t | a = b + d |
| 9 | a − b − c | b=t, c=t, r=t | a = b + c + r |
| 10 | a ÷ b × c | b=f, q=f, c=f | a = b × q |

  Take the 1 and 19 above from `terms`, not from literals.

- [x] **Step 8: Rerun.** Expect all Task 1 tests to pass.

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "*MathEvaluatorTest" --tests "*ExpressionGeneratorTest" --console=plain
```

### Task 2: Correct and wrong answers (M5.3, M5.4)

**Files:**
- Create: `core/model/MathQuestion.kt`, `core/math/Distractors.kt`, `core/math/QuestionGenerator.kt`
- Test: `core/math/DistractorsTest.kt`, `core/math/QuestionGeneratorTest.kt`

**Interfaces:**
- Consumes: everything Task 1 produces.
- Produces:

```kotlin
// core/model/MathQuestion.kt
/** Options are shuffled, so their order says nothing about which is correct. */
data class MathQuestion(val expression: MathExpression, val answer: Int, val options: List<Int>)

// core/math/Distractors.kt
internal object Distractors {
    fun pick(expression: MathExpression, answer: Int, maxNumber: Int, chooseIndex: (Int) -> Int): List<Int>
}

// core/math/QuestionGenerator.kt
internal object QuestionGenerator {
    fun next(difficulty: MdasDifficulty, previous: MathExpression?, chooseIndex: (Int) -> Int): MathQuestion
}
```

- [x] **Step 1: Write `DistractorsTest`.**

| Test | Assertions |
|---|---|
| `wrongOrderResultComesFirst` | `5 + 3 × 2`, answer 11, max 144, draw 4 → `[16, 13]` |
| `unusableWrongOrderFallsBackToNearMisses` | With draws `0, 0`: `19 + 9 × 9` (answer 100) → `[97, 98]`, because 252 is too large. `6 ÷ 2 − 2` (answer 1) → `[0, 2]`, division by zero. `2 × 3 − 5` (answer 1) → `[0, 2]`, negative. `5 + 8 ÷ 4` (answer 7) → `[4, 5]`, fraction. |
| `multiplicationOffersTableNeighbors` | For `6 × 4` (answer 24, max 100) walk every first draw. The pool is exactly 18, 20, 21, 22, 23, 25, 26, 27, 28, 30. |
| `largeSumsOfferATensMistake` | For `35 + 12` (answer 47, max 100) the pool is exactly 37, 44, 45, 46, 48, 49, 50, 57. For `10 + 10` (answer 20, max 20) it is exactly 17, 18, 19. |

- [x] **Step 2: Run and confirm it fails.** Use the Task 2 command below. Expect unresolved `Distractors`.
- [x] **Step 3: Implement `MathQuestion` and `Distractors.pick`.** `MathQuestion` requires three distinct options, none negative, including the answer.

  For two operators, take the wrong-order result first. It uses the grouping the correct evaluation did not use, through `MathEvaluator.apply`. Skip it if it is null, above `maxNumber` or equal to the answer. It uses no draw.

  Build the near-miss pool from the DD-040 rules. Remove anything outside 0 to `maxNumber`, the answer and values already taken. Sort it ascending. Draw one index at a time without replacement until there are two wrong answers.

- [x] **Step 4: Rerun.** Expect the distractor tests to pass.
- [x] **Step 5: Write `QuestionGeneratorTest`.**

```kotlin
@Test fun shuffleFollowsTheDraws() {
    val draws = ScriptedDraws(0, 0, 4, 1, 0, 4, 2, 0)
    val question = QuestionGenerator.next(HARD, previous = null, draws)
    assertEquals(11, question.answer)
    assertEquals(listOf(16, 11, 13), question.options)
    draws.assertSpent()
}
@Test fun repeatIsRedrawn() {
    val previous = MathExpression(listOf(8, 5), listOf(ADD))
    val draws = ScriptedDraws(0, 7, 4, 0, 7, 5, 0, 0, 2, 1)
    val question = QuestionGenerator.next(EASY, previous, draws)
    assertEquals(MathExpression(listOf(8, 6), listOf(ADD)), question.expression)
    assertEquals(listOf(14, 11, 12), question.options)
    draws.assertSpent()
}
@Test fun constantChooserCannotHang() {
    val previous = MathExpression(listOf(1, 1), listOf(ADD))
    val question = QuestionGenerator.next(EASY, previous) { 0 }
    assertEquals(previous, question.expression)
    assertEquals(listOf(0, 1, 2), question.options)
}
```

| Test | Assertions |
|---|---|
| `everyQuestionHasOneRightAndTwoWrongAnswers` | 20,000 per level with `Random(25)`, each passing the previous expression. The answer matches `MathEvaluator`. Three distinct options, all from 0 to 20, 100 or 144. No expression repeats back to back. |
| `correctAnswerMovesBetweenPositions` | 30,000 Medium questions with `Random(25)`. Each option position is correct 9,000 to 11,000 times. |

- [x] **Step 6: Run and confirm it fails** on the missing generator.
- [x] **Step 7: Implement `QuestionGenerator.next`.** Draw an expression up to 10 times until it differs from `previous`, then accept the last one. Evaluate it with `checkNotNull`. Pick the wrong answers. Start from `[answer, wrong1, wrong2]` and swap index 2 with `chooseIndex(3)`, then index 1 with `chooseIndex(2)`.
- [x] **Step 8: Rerun.** Expect all Task 2 tests to pass.

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "*DistractorsTest" --tests "*QuestionGeneratorTest" --console=plain
```

### Task 3: Place three answer apples

**Files:**
- Create: `core/model/AnswerApple.kt`, `core/game/AnswerPlacer.kt`
- Test: `core/game/AnswerPlacerTest.kt`

**Interfaces:**
- Consumes: `BoardSize.neighbor`, `GridPoint`. Independent of Tasks 1 and 2.
- Produces:

```kotlin
// core/model/AnswerApple.kt
data class AnswerApple(val value: Int, val cell: GridPoint)

// core/game/AnswerPlacer.kt
internal object AnswerPlacer {
    /** [snake] is head first. [nextCell] is where the head goes next. */
    fun place(board: BoardSize, snake: List<GridPoint>, nextCell: GridPoint,
        values: List<Int>, chooseCell: (Int) -> Int): List<AnswerApple>
}
```

- [x] **Step 1: Write `AnswerPlacerTest`.** For crowded boards, build the snake as the head followed by every other cell except the chosen clear ones.

| Test | Assertions |
|---|---|
| `freshBoardsUseOnlyDistantCells` | With the `ClassicConfig` starts and the head moving right, the three draw bounds are 167, 166, 165 on phone and 295, 294, 293 on tablet. Values keep their input order. |
| `distanceCountsAcrossEdges` | Phone board, snake (0,0), (1,0), (2,0), next cell (11,0). Try all 167 first draws. No apple is fewer than 4 wrapped moves from the head. (11,15) is never used. |
| `clearCellsAreUsedFirst` | Phone board, head (7,8), next (8,8). With clear cells (0,0) and (7,10), two apples take both and the third is on the body. With (0,0), (0,1), (7,10), no apple is on the body. |
| `fullBoardStillGetsThreeApples` | Zero clear cells. For `Random` seeds 0–199, three distinct cells, never the head or next cell, all at least 4 moves away. |
| `clearNextCellIsNeverUsed` | The only clear cell is (8,8), which is also the next cell. All three apples go on the body elsewhere. |
| `bodyLongerThanTheBoardWorks` | The snake lists every cell twice (384 entries). Same checks as the full board. |
| `smallestBoardWorks` | 2 × 3 board, all covered. Three distinct cells, never the head or next cell. |
| `badChoiceIsRejected` | A chooser that returns its bound throws `IllegalArgumentException`. |

- [x] **Step 2: Run and confirm it fails.** Use the Task 3 command below. Expect unresolved `AnswerPlacer`.
- [x] **Step 3: Implement `place`.** List cells row by row, as `ClassicAppleSpawner` does. Split them into the four groups in [DD-041](../decisions/DD-041-mdas-answer-placement.md#decision). For each value, draw from the first group that is not empty and remove that cell. On each axis, the wrapped distance is the smaller of the direct gap and the board size minus that gap. Name the 4 `PREFERRED_HEAD_DISTANCE`.
- [x] **Step 4: Rerun.** Expect all eight tests to pass.

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "*AnswerPlacerTest" --console=plain
```

### Task 4: Run the round (M5.5, M5.6, M5.7)

**Files:**
- Create: `core/model/MdasConfig.kt`, `core/model/MdasState.kt`, `core/game/TurnQueue.kt`, `core/game/MdasEngine.kt`
- Modify: `core/game/ClassicEngine.kt:18–23` and `:121`, to use the shared queue
- Test: `core/game/MdasEngineTest.kt`, `core/game/MdasLongRoundTest.kt`, `core/ui/drawing/MdasRenderHistoryTest.kt`

**Interfaces:**
- Consumes: `QuestionGenerator.next`, `AnswerPlacer.place`, `AnswerApple`, `MathQuestion`, `ClassicConfig`, `PlannedMove`. The history test also uses `RenderHistoryReducer.reset` and `commit`, `SnakeRenderPose` and `buildSnakeGeometry`.
- Produces:

```kotlin
// core/model/MdasConfig.kt
class MdasConfig(val start: ClassicConfig, val difficulty: MdasDifficulty, val startingLives: Int = 5) {
    val board: BoardSize get() = start.board
    companion object {
        fun phone(difficulty: MdasDifficulty): MdasConfig
        fun tablet(difficulty: MdasDifficulty): MdasConfig
    }
}

// core/model/MdasState.kt
enum class MdasStatus { READY, RUNNING, GAME_OVER }
data class AnsweredQuestion(val number: Int, val question: MathQuestion, val chosenValue: Int) {
    val isCorrect: Boolean get() = chosenValue == question.answer
}
class MdasState(
    val config: MdasConfig, snake: List<GridPoint>, val direction: Direction, pendingTurns: List<Direction>,
    val question: MathQuestion, val questionNumber: Int, answers: List<AnswerApple>,
    val lives: Int, val score: Int, val status: MdasStatus,
    val plannedMove: PlannedMove?, val lastAnswer: AnsweredQuestion?,
)

// core/game/TurnQueue.kt
/** Returns the same [pending] instance when the turn is rejected. */
internal fun queueTurn(pending: List<Direction>, active: Direction, turn: Direction): List<Direction>

// core/game/MdasEngine.kt
object MdasEngine {
    fun create(config: MdasConfig, chooseMath: (Int) -> Int, chooseCell: (Int) -> Int): MdasState
    fun turn(state: MdasState, direction: Direction): MdasState
    fun tick(state: MdasState, chooseMath: (Int) -> Int, chooseCell: (Int) -> Int): MdasState
}
```

`MdasState` copies its lists and has an `internal fun copy`, like `ClassicState`. `MdasConfig` requires at least one life and five board cells.

- [x] **Step 1: Move the queue rule.** Run the Classic tests first and record the pass. Move the `RUNNING` turn check from `ClassicEngine` into `queueTurn`, with `MAX_PENDING_TURNS`. `ClassicEngine.turn` must still return the same `state` instance for a rejected turn, because `GameViewModel` compares by identity. Rerun the Classic tests unchanged and expect the same pass.

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "*Classic*Test" --tests "*GameViewModelTest" --console=plain
```

- [x] **Step 2: Write `MdasEngineTest`.** Unless a row says otherwise, start from `MdasConfig.phone(HARD)` and use `copy` to set question `5 + 3 × 2`, options `[16, 11, 13]`, and apples 11, 16 and 13. The snake is (7,8), (6,8), (5,8). Put the apple under test at (8,8) and the others at (0,0) and (0,1). `noDraws` is a chooser that throws.

| Test | Assertions |
|---|---|
| `newRoundIsReadyWithFiveLives` | Both boards and all levels: `READY`, 5 lives, score 0, question 1, no plan, no last answer. The three apple values equal the question's options. |
| `correctAnswerScoresAndGrows` | After `turn(RIGHT)` the plan is `PlannedMove(RIGHT, GridPoint(8, 8), grows = true, hitsBody = false, collectsApple = true)`. After `tick`: score 10, 5 lives, snake (8,8), (7,8), (6,8), (5,8), question 2, `lastAnswer.isCorrect`, a different expression and three new apples. |
| `wrongAnswerCostsOneLife` | Apple 16 at (8,8). The plan has `grows = false` and `collectsApple = true`. After `tick`: score 0, 4 lives, snake (8,8), (7,8), (6,8), question 2. `lastAnswer` has chosen value 16 and answer 11. |
| `lastWrongAnswerEndsTheRound` | One life left, one turn queued, `noDraws` for both choosers. `GAME_OVER`, 0 lives, head at (8,8), no plan, empty queue, same question and number, the two uneaten apples remain. Later `turn` and `tick` return the same instance. |
| `plainMoveChangesOnlyTheSnake` | All apples elsewhere, `noDraws`. Same question instance and equal apples, score, lives and `lastAnswer`. |
| `answersWorkAcrossEveryEdge` | Both boards, all four edges, correct and wrong. Use a three-cell snake with its head on the edge and the apple on the opposite edge. |
| `bodyIsNotAnObstacle` | Snake (5,5), (5,6), (4,6), (4,5), (4,4), (5,4), (6,4), direction `UP`, turn `UP`. `hitsBody` is false. After `tick` there are 7 cells, (5,4) appears twice, and lives, score and question are unchanged. |
| `answerOnTheBodyCountsOnce` | Same snake with the correct apple at (5,4). After `tick` there are 8 cells, score 10. |
| `newApplesAvoidTheQueuedPath` | Answer at (8,8) with `UP` queued. For seeds 0–199, no new apple is at (8,8) or (8,7). |
| `turnsFollowTheClassicRules` | First swipe `LEFT` is ignored. At most two queued turns. Repeats and reversals return the same instance. One turn is used per tick. |
| `snapshotsKeepTheirOwnLists` | Changing the lists passed to `MdasState` does not change it. |
| `configNeedsLivesAndRoom` | Zero lives and a 2 × 2 board are rejected. A 2 × 3 board is accepted. |

- [x] **Step 3: Run and confirm it fails.** Use the Task 4 command below. Expect unresolved `MdasEngine` and `MdasState`.
- [x] **Step 4: Implement the config, state and engine.** The planned move holds `hitsBody = false`, `collectsApple` when an answer is at the destination, and `grows` when that answer is correct. On `tick`:
  1. If not `RUNNING`, return the same instance.
  2. Move the head. Keep the tail only if the move grows.
  3. No apple: keep the question and apples.
  4. Correct: +10. Wrong: one life less. Record `lastAnswer`. If no lives remain, finish without drawing.
  5. After an answer, work out the next direction and cell first. Then draw the next question, passing the current expression, and place its options.
  6. Use one queued turn and plan the next move from the new apples.
- [x] **Step 5: Rerun.** Expect all engine tests to pass.
- [x] **Step 6: Write `MdasLongRoundTest`.** Start with a 400-cell body on the phone board, laid along a path of legal neighbors that crosses edges. Run 20,000 ticks with random turns from `Random(25)`. Reset lives to 5 with `copy` before each tick so the round continues. After each tick assert:
  - The length grew by one only on a correct answer. The score is 10 times the correct answers.
  - Neighboring body entries are one wrapped move apart.
  - There are three distinct apple cells, and the values equal the question's options.
  - Right after an answer, no apple is at the head or the planned destination.
  - `hitsBody` is false and the status is `RUNNING`.

  At the end, assert at least one correct answer, one wrong answer and one wrapped move. Repeat with a snake that covers all 192 cells, for 2,000 ticks.
- [x] **Step 7: Write `MdasRenderHistoryTest`.** This proves the existing renderer input works for a self-overlapping snake. It changes no drawing code.
  - `loopingSnakeKeepsEveryVisit`: a 12-cell snake circles the square (3,3), (4,3), (4,4), (3,4) three times, head at (3,3), direction `UP`. Put the correct apple at (4,4). Turn right, down, left, up repeatedly for 40 ticks, queueing the next turn before each tick. Commit each plan to the history. After every tick, the visits from `tailOrdinal` to `headOrdinal`, wrapped onto the board, equal the snake from tail to head. `buildSnakeGeometry` at 0.5 gives finite values and a tail distance below the head distance.
  - `finalWrongAnswerMatchesTheHistory`: after the last life is lost, the history still matches the snake.
- [x] **Step 8: Run both new tests.** They may pass at once, because they check finished code. To prove they can fail, temporarily change the expected length by one, see the failure and restore it. If a real mismatch appears in the drawing code, stop and report it. Do not change the renderer here.

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "*Mdas*Test" --console=plain
```

- [x] **Step 9: Run the full check.** Expect passing builds, no failed tests and zero lint errors.

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:lintDebug --console=plain
```

- [x] **Step 10: Report.** Add a **Session B report** here under Steps: changed files, red and green results, final counts, models and anything skipped. The controlling session reviews the diff, reruns the checks and writes the worklog.

### Session B report

**Date:** 2026-12-23 · **Model:** `claude-sonnet-5-6`, one implementer for all four tasks, no subagents. The planned high effort is not something I can confirm. · **Baseline:** `9c15360` plus uncommitted changes. Nothing was committed or staged.

**Result:** all steps done. The controlling session's review and the Definition of done are still open.

**Changed files** (under `app/src/main/java/com/acp/snakemath/`):

- New in `core/model/`: `MathExpression`, `MathQuestion`, `AnswerApple`, `MdasConfig`, `MdasState`.
- New in `core/math/`: `MathEvaluator`, `DifficultyProfile`, `ExpressionGenerator`, `Distractors`, `QuestionGenerator`.
- New in `core/game/`: `AnswerPlacer`, `TurnQueue`, `MdasEngine`.
- Edited: `core/game/ClassicEngine.kt`, only to use the shared turn queue.
- New tests under `app/src/test/java/com/acp/snakemath/`: `testutil/ScriptedDraws`, and the eight test classes named in Tasks 1 to 4.

**Red then green:**

| Task | Red | Green |
|---|---|---|
| 1 | Unresolved `MathExpression` and `MathEvaluator`, then unresolved `ExpressionGenerator` and `DifficultyProfile` | 9 tests |
| 2 | Unresolved `Distractors`, then unresolved `QuestionGenerator` | 9 tests |
| 3 | Unresolved `AnswerPlacer` | 8 tests |
| 4 | Unresolved `MdasConfig`, `MdasState` and `MdasEngine` | 16 tests |

The long-round and history tests passed on their first run. With their expected lengths broken by one, and the engine passing the wrong next cell to the placer, four tests failed. All three files were then restored.

Classic and view model tests passed before the queue move. After it they passed unchanged, 95 tests.

**Full check** (`assembleDebug`, `assembleRelease`, `testDebugUnitTest`, `lintDebug`): build successful. 201 tests (42 new), 0 failures, 0 errors, 0 skipped. Lint: 0 errors and 33 warnings, none in a new or changed file.

**Differences from the plan:**

- `newApplesAvoidTheQueuedPath` also runs on a crowded board. On the plan's three-cell snake the 4-move rule alone keeps apples off that path, so the test could not fail.
- The checked draw helper sits in `ExpressionGenerator.kt` and `bindsTighter` in `MathEvaluator.kt`. `MathExpression` requires at least one operator.

**Skipped:** release and pacing unit tests (not in the plan's command), and any emulator or phone check.

**Note for review:** `AGENTS.md`, the PRD, the tracker, the architecture, the design-system README and the prototype handoff show as modified. I did not edit them.

## What M6 will read

M6 needs no engine change. It keeps an `MdasState` where Classic keeps a `ClassicState`.

| Screen part | Source |
|---|---|
| Question card | `question.expression` operands and operators. M6 maps operators to `+ − × ÷` and to spoken words in string resources. |
| Answer apples | `answers` → `RenderApple(cell, value.toString())`, which already draws labels |
| Hearts | `lives` out of `config.startingLives` |
| Score, results and retry | `score`, `status`, and a new round from the same `config` |
| Right or wrong message | `lastAnswer`. Its `number` tells one message from the next. |
| Moving snake | `direction` and `plannedMove` in `SnakeRenderPose`, with `RenderHistoryReducer` |

Read the three warnings in [DD-042](../decisions/DD-042-mdas-separate-engine.md#consequences) before planning M6.

## Definition of done

- [x] Every level produces questions inside the DD-040 limits, with one correct and two distinct wrong answers.
- [x] Precedence, left to right order and exact division pass with the PRD examples.
- [x] Rounds start with five lives. Only a wrong answer removes one. The fifth ends the round.
- [x] A correct answer gives +10 and one cell, including across an edge and on the body.
- [x] Three valid apples appear on empty, crowded and fully covered boards, never in the head's current or next cell.
- [x] A 400-cell snake runs for 20,000 moves with every rule intact, and the renderer history matches a looping snake.
- [x] Existing Classic tests pass without edits.
- [x] Debug and release builds, all JVM tests and lint pass. The report and independent review are linked.

## Existing behaviour that must not change

- Classic movement, collision, crickets, scoring, turn queue and full-board completion.
- The MDAS placeholder screen and difficulty selection. MDAS stays unplayable in the app until M6.
- `PlannedMove`, `RenderHistory` and all drawing code.

## Files and lines that matter

Line numbers refer to `9c15360`, under `app/src/main/java/com/acp/snakemath/`.

- `core/game/ClassicEngine.kt:13–25` — turn rules to share. `:97–104` shows how a move is planned.
- `core/game/ClassicAppleSpawner.kt:7–19` — cell listing and choice check to follow
- `core/model/ClassicState.kt:14–42` — list copying and internal `copy`
- `core/model/ClassicConfig.kt:4–33` — start positions reused by `MdasConfig`
- `core/model/PlannedMove.kt:4–11` — shared with the renderer
- `core/model/BoardSize.kt:11–14` — wrapping
- `core/ui/drawing/RenderHistory.kt:18–41` — history reset and commit
- `feature/game/GameViewModel.kt:64–68` — why a rejected turn must return the same instance

## Reference

No screen work. The [MDAS mockup](../assets/mockups/mdas-gameplay-v3.png) shows `5 + 3 × 2` with 11, 16 and 13, which this engine can produce.

## Out of scope

MDAS screens, view model changes, navigation, saved scores, sound, symbols and spoken text, renderer changes, crickets in MDAS, automatic difficulty, device tests, tracker and PRD edits, and commits.
