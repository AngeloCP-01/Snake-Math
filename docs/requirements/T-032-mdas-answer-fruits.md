# T-032 Fruits for the MDAS answers

**Owner:** Dev with Claude · **Created:** 2026-12-24 · **Source:** Dev's request, 2026-12-24
**Status:** Approved by Dev's request on 2026-12-24. Done on 2026-12-24, see the [worklog](../worklog/T-032-T-033-2026-12-24.md).
**Implementation:** Sonnet, high effort. Simple: drawing and one card row, no rule changes.

## Requirement

In MDAS the three answers are an orange, a guava and an apple. The question card shows each fruit, then its number ([DD-055](../decisions/DD-055-fruits-for-mdas-answers.md)).

## Steps

1. Test first: `MathQuestion.fruitOf(value)` gives ORANGE, GUAVA, APPLE by position in `options`. It replaces `letterOf`.
2. `RenderApple.label` becomes a fruit (default APPLE). Rename types only if it keeps the change small. Classic calls stay as they are.
3. Draw the orange and guava beside the apple in `AppleDrawing.kt`. Copy the shapes and colours from [`fruits.js`](../design-system/modes-redesign/fruits.js). Colours go in `GameDrawingTokens.kt`. Create paths once, not per frame. Remove the label drawing and its tokens if nothing uses them.
4. MDAS fruits are drawn 1.15 times larger, as the lettered apples were. Classic's apple does not change by one pixel.
5. `QuestionCard`: fruit icon then number, using the same drawing code. The row keeps its fixed heights. The icon scales down with the row.
6. Text: TalkBack says "orange, 11". The board description names the three fruits. Change MDAS help text from apple to fruit.
7. Update debug scenes and tests that used letters. Do not weaken a check: a test that the labels are readable becomes a test that the three fruits differ.

## Definition of done

- [x] The card shows orange, guava, apple with their numbers, in that order, for every question
- [x] The fruit on the board stands for the same number as in the card (test)
- [x] Three-digit answers fit at 320 dp wide and 200% text (test)
- [x] TalkBack text names the fruit and the number (test)
- [x] Classic's apple is unchanged (existing tests pass)
- [x] Unit tests, builds and lint pass

## Existing behaviour that must not change

- Rules, scoring, lives, spawning, question generation, board size and position
- Draw order: the snake passes over the fruits as before

## Files and lines that matter

- `core/ui/components/MathText.kt`, `QuestionCard.kt`
- `core/ui/drawing/AppleDrawing.kt`, `RenderPose.kt`, `core/ui/theme/GameDrawingTokens.kt`
- `feature/mdas/MdasGameScreen.kt`, `res/values/strings.xml`
- `androidTest/.../core/ui/drawing/MdasBoardTest.kt`, `feature/mdas/MdasGameScreenTest.kt`, `debug/.../InspectionScenes.kt`

## Reference

[fruits.png](../design-system/modes-redesign/fruits.png)

## Out of scope

- More fruits, fruit animation, new sounds, Classic

## Implementation report

**Date:** 2026-12-24 · **By:** Session B (Claude Sonnet 5.6, high effort) · **Base:** `17cea23` on `feature/m7-modes-fruits`, not committed.

### What changed

- `MathQuestion.fruitOf(value)` replaces `letterOf`. It gives orange, guava, apple by position in `options`.
- `RenderApple.label` is now `fruit` (default `APPLE`) plus `scale` (default 1). Classic passes neither. MDAS passes 1.15.
- `AppleDrawing.kt` draws the three fruits from the shapes in `fruits.js`. Paths are made once. Drawing allocates nothing. The letter drawing, its tokens and the board's font loading are gone.
- `FruitIcon.kt` (new) draws the same fruit in the question card.
- The card shows fruit then number. TalkBack says "orange, 11". The board description and the MDAS help text say fruit.
- Debug scenes use fruits. `crossing-labels` is now `crossing-fruits`.
- Tests: `MathTextTest` (new). The letter tests are now fruit tests. "Labels are readable" is now "the three fruits differ in shape and brightness, and are large".

### Results

| Check | Result |
|---|---|
| New unit test before the code | Failed to compile, as expected (no `Fruit`, no `fruitOf`) |
| `assembleDebug`, `testDebugUnitTest`, `assembleDebugAndroidTest` | Passed. 304 unit tests, 0 failures |
| `MdasGameScreenTest` | 11 passed, 1 opt-in skipped |
| `MdasGameLayoutTest` | 4 passed, including 320 dp at 200% text with three-digit answers |
| `MdasBoardTest` | 7 passed, 1 opt-in skipped |
| `GameBoardTest` | 6 passed |

Device: `emulator-5554`, API 34. Screenshot of a round: [mdas-round.jpg](../verification/T-033/mdas-round.jpg).

Lint, pacing and Classic results are in the [T-033 report](T-033-modes-screen-redesign.md#implementation-report). They were run once for both tasks.

### Open points

- Old text about letters is still in `AGENTS.md`, the PRD (lines 136, 273, 325), `docs/design-system/README.md` (lines 67, 152, 164, 225) and DD-052. I was told not to edit the first two. All need an update at review.
- Not tried on the Vivo phone.
