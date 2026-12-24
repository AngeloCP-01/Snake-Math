# T-034 Level screen redesign

**Owner:** Dev with Claude · **Created:** 2026-12-24 · **Source:** Dev's request, 2026-12-24
**Status:** Design approved by Dev on 2026-12-24. In progress.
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

- [ ] The phone, small phone and tablet screens match the designs
- [ ] The sizes in `DifficultyLayoutTest` fit with nothing cut off or overlapping, up to 200% text; each card and PLAY are at least 48 dp high (test)
- [ ] Tapping anywhere on a card selects it, only one is selected, Easy is first (test)
- [ ] PLAY starts the selected level, and the choice survives going back and rotation as before (existing tests)
- [ ] The snakes draw once and then rest
- [ ] Build, unit tests and lint pass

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
