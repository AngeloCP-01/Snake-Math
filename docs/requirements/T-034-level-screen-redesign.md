# T-034 Level screen redesign

**Owner:** Dev with Claude · **Created:** 2026-12-24 · **Source:** Dev's request, 2026-12-24
**Status:** Done on 2026-12-24. Design approved by Dev. [Worklog](../worklog/T-034-2026-12-24.md)
**Implementation:** Sonnet, high effort. Simple: one screen from an approved picture.

## Requirement

A child or parent can compare the three levels at once and see which one is picked ([DD-057](../decisions/DD-057-level-cards.md)).

## Steps

1. Update the screen's tests first, then rebuild `DifficultyScreen` from the reference. Sizes and colours are in [level.html](../design-system/level-redesign/level.html).
2. Reuse what T-033 made: the header style, `StillBoard` for the snakes, `PlayIcon`, `EntryPrimaryButton`, `lineBox`, theme tokens. Share code with `ModesScreen` where it is the same; do not copy it.
3. Title "CHOOSE A LEVEL". Texts "Add and subtract", "All four signs", "Mixed questions". Examples `7 + 5`, `6 × 7`, `5 + 3 × 2`, made with `MathExpression` like the Modes picture.
4. One card is one radio button. TalkBack reads the level, then the existing guidance text with the ages. Pictures, signs and check mark are silent.
5. When space is short, remove the snakes, then the example questions. Decide from measured space and text size.
6. From 840 dp wide: three cards side by side, PLAY centred below.

## Definition of done

- [x] The phone, small phone and tablet screens match the designs
- [x] The sizes in `DifficultyLayoutTest` fit with nothing cut off or overlapping, up to 200% text; each card and PLAY are at least 48 dp high (test)
- [x] Tapping anywhere on a card selects it, only one is selected, Easy is first (test)
- [x] PLAY starts the selected level, and the choice survives going back and rotation as before (existing tests)
- [x] The snakes draw once and then rest
- [x] Build, unit tests and lint pass

## Existing behaviour that must not change

- Navigation, back, tap sounds, level retention, question rules
- The level name on the results card

## Files and lines that matter

- `feature/difficulty/DifficultyScreen.kt`, `feature/modes/ModesScreen.kt`, `ModePicture.kt`
- `core/ui/drawing/StillBoard.kt`, `core/ui/components/EntryControls.kt`, `core/ui/theme/`
- `androidTest/.../feature/difficulty/`, `app/navigation/`

## Reference

[phone.png](../design-system/level-redesign/phone.png)

## Out of scope

- The mode's name, other screens, new image files, moving pictures

## Implementation report

2026-12-24, Claude Sonnet 5.6. Base commit `82f9e30`, changes not committed.

### What changed

- The level screen now has three cards (name, ages, example, short text, four signs), a "CHOOSE A LEVEL" header and a wide PLAY button. From 840 dp the cards stand side by side.
- The whole card is one radio button. TalkBack reads the level and its old guidance text. Everything drawn on the card is silent.
- The screen measures the cards once: snakes go first, then the examples. At large text the short text may wrap, or shrink to one line when there is no room.
- Shared with Modes: the header, the card shadow, the still-picture scene builder and fixed-size picture text. `EntryPrimaryButton` takes a label style. A still picture can now be placed at the left.
- Files: `feature/difficulty/DifficultyScreen.kt` and new `LevelCard.kt`; `feature/modes/ModesScreen.kt`, `ModePicture.kt`; `core/ui/components/EntryControls.kt`, `LineBox.kt`; `core/ui/drawing/StillBoard.kt`; `core/ui/theme/Color.kt`, `Dimens.kt`, `Type.kt`; `res/values/strings.xml`; the two level test classes.

### Results (emulator-5554, API 34)

- Build and test APK: pass. Unit tests: 304, 0 failures. Lint: 0 errors, 37 warnings.
- The new level tests failed on the old screen first (5 of 6), then passed: 6 of 6.
- Navigation (`ModeEntry`, `NavigationRecreation`, `Mdas`): 19 of 19.
- Modes screen and layout tests: 7 of 7, in both orders. Screen tests alone: 5 of 5, three times.
- Level and Modes classes in one run: 12 of 13, twice. `ModesScreenTest.picturesDrawOnceAndThenRest` timed out on its first screen capture (fixed 2 s limit). The device log shows a 3.4 s first frame there, after the long level layout test. Memory stayed low. A slow emulator is the likely cause, not proven. The test is unchanged.
- Screenshots: [phone](../verification/T-034/phone.jpg), [200% text](../verification/T-034/phone-200.jpg), [small phone](../verification/T-034/small.jpg), [tablet](../verification/T-034/tablet.jpg). Emulator size, density and text size were restored.

### Changed checks

The old layout test expected 224 dp level rows and PLAY, and a guidance line under them. The design removes these. The new test keeps the nine size and text profiles, no scrolling, nothing cut off or overlapping, and checks the guidance on each card.

### Not run

Full device suite, renderer tests, timing measurements, real phone, listening with TalkBack.

### Differences from the pictures

- The game draws the snakes, so the tail and spots differ a little.
- On the tablet emulator the taskbar makes the cards shorter than in the picture.

### Open points

- The example question keeps its size at large text, like the Modes picture. At 200% it looks small beside the names.
- At 200% text all cards keep room for a two-line short text, so that they line up.
