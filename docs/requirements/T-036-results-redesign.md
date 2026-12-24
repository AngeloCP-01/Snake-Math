# T-036 Results redesign

**Owner:** Dev with Claude · **Created:** 2026-12-24 · **Source:** Dev's request, 2026-12-24
**Status:** Design approved by Dev on 2026-12-24. Starts after T-035.
**Implementation:** Sonnet, high effort. Simple: two cards and one remembered number.

## Requirement

When a round ends, the player sees the score, learns what went wrong, and is praised for a new best ([DD-059](../decisions/DD-059-results-cards.md)).

## Steps

1. Test first: `GameUiState` keeps the best score from before the round. It is taken when the round starts, or when the scores finish loading while the round's score is still 0. Otherwise it is unknown. TRY AGAIN takes it again.
2. Test first: a new best means the old best is known and the score is higher. An equal score is not a new best.
3. Rebuild both overlays from the reference. Share one card for title, mode chip, scores and buttons. Sizes and colours are in [results.html](../design-system/results-redesign/results.html).
4. Math Fruits: the solved question, "You ate" and "Right answer" with `FruitIcon` and the numbers. The fruit comes from `question.fruitOf(value)`.
5. Classic: a still picture with `StillBoard` and "You bumped into your own body."
6. New best: "You beat your best by N points!", or "Your first best score!" when the old best was 0. Math Fruits keeps its question box. A full board uses the gold look with BOARD COMPLETE.
7. TalkBack reads the title, mode, score, best, the explanation and the buttons, in that order. Red and lime are never the only sign: the texts say which is which.
8. When space is short, drop the Classic picture. After that the card scrolls, and every part stays reachable.

## Definition of done

- [ ] The three phone cards and the small phone card match the designs
- [ ] A new best shows only when the old best was really beaten; tie, unknown and first score behave as above (tests)
- [ ] The eaten and the right fruit match the question card of that round (test)
- [ ] Nothing is cut off at the sizes tested today, up to 200% text; both buttons are at least 48 dp high and reachable (test)
- [ ] TRY AGAIN keeps the mode and level, HOME goes Home (existing tests)
- [ ] Build, unit tests and lint pass

## Existing behaviour that must not change

- Scoring, saving, the end of a round, the frozen board behind the card, sounds, the dash for unavailable scores

## Files and lines that matter

- `feature/results/`, `core/ui/components/GameOverlayCard.kt` (the pause card uses it too and must not change)
- `feature/game/GameUiState.kt`, `GameViewModel.kt`, `GameRoute.kt`
- `core/ui/drawing/StillBoard.kt`, `core/ui/components/FruitIcon.kt`

## Reference

[phone.png](../design-system/results-redesign/phone.png)

## Out of scope

- A LEVELS button, the pause card, animation, new sounds, new image files
