# T-033 Modes screen redesign

**Owner:** Dev with Claude · **Created:** 2026-12-24 · **Source:** Dev's request, 2026-12-24
**Status:** Design approved by Dev on 2026-12-24 ("yes thats good"). In progress, after T-032.
**Implementation:** Sonnet, high effort. Simple: one screen from an approved picture.

## Requirement

Each mode card shows a still picture of its game, so a child sees what the mode is before reading ([DD-056](../decisions/DD-056-modes-screen-cards.md)).

## Steps

1. Add a still board picture component in `core/ui/`. Draw the snake, fruits and grid with the game's own drawing code (`SnakeDrawing`, the prepared head, the fruit drawing), not a copy of it. It must not run a loop, and must not redraw while nothing changes. It has no semantics of its own.
2. Rebuild `ModeCard` from the reference: picture, two-colour name, one-line description, info button, trophy with BEST and the score, PLAY with the triangle icon. Reuse `Trophy` and the Home play icon if there is one. Colours, type and sizes come from the theme.
3. Title "CHOOSE A MODE". Descriptions "Eat apples. Avoid your own body." and "Solve it. Eat the right fruit." All text in `strings.xml`.
4. TalkBack: buttons say "Play Classic Apple" and "Play MDAS Learning". Scores keep "Classic best, 120" and "MDAS best, 340". The name is read as one phrase.
5. When space is short, remove in this order: description, answers row, whole picture. Decide from the measured space and text size, not from device names.
6. Tablet at 840 dp and wider: the two cards side by side.
7. Update tests that find the buttons by "CLASSIC" and "MDAS" or the title by "Modes". Keep every check they made.

## Definition of done

- [ ] The phone, small phone and tablet screens match the three designs
- [ ] All nine sizes in `ModesLayoutTest` fit with nothing cut off or overlapping, up to 200% text; PLAY is at least 48 dp high, info and Back are 48 dp (test)
- [ ] PLAY on Classic starts Classic, PLAY on MDAS opens the level choice (test)
- [ ] The info dialogs, their focus return and the score fallback (dash) work as before (test)
- [ ] The picture draws once and then rests (test)
- [ ] Unit tests, builds and lint pass

## Existing behaviour that must not change

- Navigation, back, tap sounds, info dialogs, saved scores, protection against double taps
- Home and every other screen

## Files and lines that matter

- `feature/modes/ModesScreen.kt`, `ModeInformationDialog`, `core/ui/components/EntryControls.kt`, `HomeArtwork.kt`
- `core/ui/drawing/GameBoard.kt`, `SnakeDrawing.kt`, `RenderPose.kt`: read before step 1
- `androidTest/.../feature/modes/`, `app/navigation/`

## Reference

[phone.png](../design-system/modes-redesign/phone.png). Sizes and spacing are in [modes.html](../design-system/modes-redesign/modes.html); [small.png](../design-system/modes-redesign/small.png) and [tablet.png](../design-system/modes-redesign/tablet.png) show the other two layouts.

## Out of scope

- Moving pictures, other screens, new image files
