# T-036 Results redesign

**Owner:** Dev with Claude · **Created:** 2026-12-24 · **Source:** Dev's request, 2026-12-24
**Status:** Done on 2026-12-24. Design approved by Dev. [Worklog](../worklog/T-035-T-036-2026-12-24.md)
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

- [x] The three phone cards and the small phone card match the designs
- [x] A new best shows only when the old best was really beaten; tie, unknown and first score behave as above (tests)
- [x] The eaten and the right fruit match the question card of that round (test)
- [x] Nothing is cut off at the sizes tested today, up to 200% text; both buttons are at least 48 dp high and reachable (test)
- [x] TRY AGAIN keeps the mode and level, HOME goes Home (existing tests)
- [x] Build, unit tests and lint pass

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

## Implementation report

Session B, 2026-12-24, Sonnet 5.6 (`claude-sonnet-5-6`). Baseline `73015d6` on `feature/m7-math-fruits` plus the T-035 changes, not committed.

### What changed

- `GameUiState.previousBest` is the saved best from before the round, or null. `beatenBest` is that value only when the score is higher. `GameViewModel` takes it when the round starts, or when scores load while the score is still 0.
- One card for both modes (`ResultsCard`): title, mode chip, score box, explanation, TRY AGAIN, HOME.
- Math Fruits: the solved question, then "You ate" and "Right answer" with the fruit and number.
- Classic: a still picture and "You bumped into your own body." The picture is left out before the card starts to scroll.
- New best: gold edge, trophy, OLD BEST and the praise line. A full board has the gold edge and BOARD COMPLETE.
- The results dim is `rgba(1,20,10,.72)`. The pause dim is as before.
- Strings `final_score`, `final_best` and `mdas_picked` are no longer used and were removed.

### Files

- New: `core/ui/components/RoundCard.kt`, `feature/results/ResultsCard.kt`, `androidTest/.../feature/results/ResultsOverlayTest.kt`.
- Changed: `ClassicResultsOverlay.kt`, `MdasResultsOverlay.kt`, `GameUiState.kt`, `GameViewModel.kt`, `ClassicGameScreen.kt`, `MdasGameScreen.kt`, `GameScreenParts.kt`, `StillBoard.kt` (a heading for the still snake), `EntryControls.kt` (own icon), `PillButton.kt` (label style), `HomeArtwork.kt` (restart icon colour), `Color.kt`, `Type.kt`, `Dimens.kt`, `strings.xml`.
- Tests changed: `GameViewModelTest`, `MdasGameViewModelTest`, `MdasGameScreenTest`, `MdasGameLifecycleTest`.
- `GameRoute.kt` and `GameOverlayCard.kt` did not need changes.

### Parts for T-037

`RoundCard` (frame, gold edge, scrolling, `droppable()`), `CardTitle`, `CardModeChip`, `CardScores` with `CardColumn`, `CardScore` and `CardBest`, `CardPrimaryButton`, `CardSecondaryButton`. For a button row, give two `CardSecondaryButton`s a weight in a `Row`; no screen does that yet.

### Changed checks

- `MdasGameScreenTest` and `MdasGameLifecycleTest`: "You picked 16" is gone from the design. They now check both fruit boxes, by fruit name and number. The level on the chip is now in capitals ("HARD").
- `ClassicCricketScreenTest`: I changed it by mistake to expect "NEW BEST!". Its round has no score storage, so "GAME OVER" is right. It is back to its original text and has no diff.

### Checks

- Tests first: the unit tests failed to compile, then 5 of 310 failed with stubs. `ResultsOverlayTest` failed 10 of 10 on the old cards.
- Build, unit tests (310 run, 0 failed) and lint (0 errors, 37 warnings) pass. One warning from the new code was fixed; no warning is left in it.
- `emulator-5554`, API 34:
  - `ResultsOverlayTest`: 11 passed. Includes 7 card states at 9 sizes and 4 text sizes (up to 200%).
  - `ClassicGameScreenTest`, `MdasGameScreenTest`, `ClassicCricketScreenTest`, both lifecycle and layout classes, `SecondaryButtonTest`, `EntryControlsTest`: 60 run, 58 passed, 2 failed. Both failures were my wrong edit of `ClassicCricketScreenTest` (`pairSupportsPauseCatchGrowthResultsAndRetry`, `ordinaryLaunchWithTheMeshSupportsTheSameCricketFlow`: "The component with (... contains '2') && (... PaneTitle = 'NEW BEST!') is not displayed"). After restoring it: that class, 5 passed.
  - Navigation (4 classes), `MainActivityTest`, `HomeComponentsTest`, `HomeScreenTest`, `ModesLayoutTest`, `DifficultyLayoutTest`, `DifficultyScreenTest`: 44 passed.
  - `ModesScreenTest` alone: 5 passed.
- Other runs on the way: the first run of `ResultsOverlayTest` on the new cards failed 1 test (a test matched two "BEST" texts) and its fit test was too slow, so I stopped that run; the second failed the fit test because it did not allow for the card being scrolled. Both were test faults.
- The 200% picture showed one fruit box label large and the other small. A test for the drawn size failed (19 px and 14 px capitals), then passed after the fix.
- The pause card was captured before and after at three sizes: all three images are byte-identical.
- Saved best scores after all runs: Classic 80, Math 30, as before. Screen size, density, font scale and media volume are as they were.
- The last change (one import in `RoundCard.kt`) came after the device runs. Build, unit tests and lint were run again after it.

### Pictures

[phone-math](../verification/T-036/phone-math.jpg), [phone-classic](../verification/T-036/phone-classic.jpg), [phone-new-best](../verification/T-036/phone-new-best.jpg), [small](../verification/T-036/small.jpg), [phone-200](../verification/T-036/phone-200.jpg), [tablet](../verification/T-036/tablet.jpg). They show the real game screens with set-up rounds, not rounds played by hand.

### Differences from the pictures

- The snake, trophy and buttons are the app's own drawings. The tail is shorter and the grid lines differ a little.
- The icon sits 8 dp from "TRY AGAIN" (10 in the mockup).
- On a wider phone the card stops at 360 dp wide.
- At large text the two fruit box labels shrink together, so they stay the same size.

### Choices the pictures do not cover

- Math Fruits with a new best: the praise line is above the question box.
- Full board: trophy and the BEST box; if the old best was beaten, OLD BEST and the praise line.
- The small sizes are used when less than 640 dp of height is free.

### Not run and open points

- The full device suite (by instruction), other API levels, a real phone.
- TalkBack was not switched on. The reading order is checked from the positions and spoken texts.
