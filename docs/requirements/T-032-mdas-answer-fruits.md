# T-032 Fruits for the MDAS answers

**Owner:** Dev with Claude · **Created:** 2026-12-24 · **Source:** Dev's request, 2026-12-24
**Status:** Approved by Dev's request on 2026-12-24. In progress.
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

- [ ] The card shows orange, guava, apple with their numbers, in that order, for every question
- [ ] The fruit on the board stands for the same number as in the card (test)
- [ ] Three-digit answers fit at 320 dp wide and 200% text (test)
- [ ] TalkBack text names the fruit and the number (test)
- [ ] Classic's apple is unchanged (existing tests pass)
- [ ] Unit tests, builds and lint pass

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
